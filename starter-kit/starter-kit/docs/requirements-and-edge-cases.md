# PawCare Clinic – Requirements, API Specification & Edge Cases

## 1. Overview & System Baseline
- **Stack**: Java 17 + Spring Boot 3.3.5 (Gradle) + MySQL 8 (port `8080`), React 18 + Vite (port `5173`).
- **System Date**: `TODAY = 2026-12-20` (configured via `PAWCARE_TODAY`).
- **Seed Data (`database/init.sql`)**: 9 stays (#1 Milo, #2 Bong, #3 Lucky, #4 Kiki CANCELLED, #5 Max COMPLETED, #6–#9 Su/Bi/Na/Xoai SMALL BOOKED on `2026-12-26`).

## 2. Database Schema Extensions
1. **`stays` table** (extended via JPA `ddl-auto=update` with safe defaults for existing seed rows):
   - Existing: `id`, `pet_name`, `owner_name`, `kennel_type`, `check_in_date`, `nights`, `total_price`, `status`
   - Added:
     - `reschedule_count INT NOT NULL DEFAULT 0`
     - `total_fee INT NOT NULL DEFAULT 0`
     - `discount INT NOT NULL DEFAULT 0`
     - `final_amount INT NULL`
     - `loyalty_code VARCHAR(50) NULL`
2. **`reschedule_logs` table** (new table):
   - `id BIGINT AUTO_INCREMENT PRIMARY KEY`
   - `stay_id BIGINT NOT NULL` (FK -> `stays.id`)
   - `old_date DATE NOT NULL`
   - `new_date DATE NOT NULL`
   - `days_before INT NOT NULL`
   - `fee INT NOT NULL`
   - `rescheduled_on DATE NOT NULL`

## 3. API Specification & Edge Cases

### Problem 1: Core Stay Management
1. **`GET /api/stays?petName={q}&status={s}`**
   - Returns list of stays ordered by `id ASC`.
   - `petName`: optional; trim leading/trailing whitespace, case-insensitive substring match (`" milo "` matches `"Milo"`). Blank/omitted -> no petName filter.
   - `status`: optional; blank/omitted -> all statuses; valid values: `BOOKED`, `CANCELLED`, `COMPLETED`. Any other non-blank value -> `400 { "error": "..." }`.
2. **`POST /api/stays`**
   - Body: `{ "petName", "ownerName", "kennelType", "checkInDate", "nights" }`.
   - Pricing: `SMALL = 200,000 VND/night`, `LARGE = 250,000 VND/night`, `totalPrice = pricePerNight * nights`.
   - Edge cases:
     - Blank/missing `petName` or `ownerName` -> `400`.
     - Invalid `kennelType` (not `SMALL`/`LARGE`) -> `400`.
     - Invalid date format or non-existent calendar date (e.g., `2026-02-31`, `2026-13-01`) -> `400`.
     - `checkInDate < TODAY` (e.g., `2026-12-19`) -> `400`.
     - `nights < 1` or `nights > 30` or non-integer -> `400`.
     - Already 4 `BOOKED` stays on `checkInDate` with same `kennelType` (e.g., `SMALL` on `2026-12-26`) -> `409`.
     - `LARGE` on `2026-12-26` still succeeds (`201`) because `SMALL` and `LARGE` capacities are separate.
   - Success: `201 Created` with created stay (`status = BOOKED`).
3. **`POST /api/stays/{id}/cancel`**
   - Stay not found -> `404`.
   - Status is `CANCELLED` or `COMPLETED` -> `409`.
   - Success: `200 OK`, updates `status = CANCELLED` without deleting the row from MySQL.

### Problem 2: Reschedule Stay & History
1. **`POST /api/stays/{id}/reschedule`**
   - Body: `{ "newDate": "YYYY-MM-DD" }`.
   - Validation order & edge cases:
     - Stay not found -> `404`.
     - Status != `BOOKED` (`CANCELLED` or `COMPLETED`) -> `409`.
     - `newDate` missing, invalid format, invalid calendar date (`2026-02-31`), `< TODAY`, or equal to current `checkInDate` -> `400`.
     - `daysBefore = ChronoUnit.DAYS.between(TODAY, stay.checkInDate) < 0` -> `409`.
     - `rescheduleCount >= 2` (3rd attempt) -> `409`.
     - `BOOKED` count on `newDate` for same `kennelType` >= 4 -> `409`.
   - Fee tiers:
     - `daysBefore >= 3` -> `fee = 0`
     - `daysBefore in [1, 2]` -> `fee = round(totalPrice * 0.15)`
     - `daysBefore == 0` -> `fee = round(totalPrice * 0.30)`
   - Updates `checkInDate`, `rescheduleCount += 1`, `totalFee += fee`, inserts row in `reschedule_logs`.
   - Response (`200 OK`): `{ "stay": {...}, "fee": <int>, "history": [ ... ] }`.
2. **`GET /api/stays/{id}/reschedules`**
   - Stay not found -> `404`.
   - Success (`200 OK`): list of `RescheduleLog` entries for stay ordered by `id ASC`.

### Problem 3: Complete Stay & Daily Report
1. **`POST /api/stays/{id}/complete`**
   - Optional body: `{ "loyaltyCode": "PAW10" }` (empty/missing body allowed).
   - Edge cases:
     - Stay not found -> `404`.
     - Status != `BOOKED` -> `409`.
     - `loyaltyCode` omitted or blank -> `discount = 0`.
     - `loyaltyCode == "PAW10"` and `nights < 2` -> `400`.
     - `loyaltyCode == "PAW10"` and `nights >= 2` -> `discount = min(round(totalPrice * 0.10), 100000)`.
     - Any other non-blank `loyaltyCode` -> `400`.
   - Sets `status = COMPLETED`, `discount`, `finalAmount = totalPrice + totalFee - discount`.
   - After `COMPLETED`, further cancel/reschedule/complete calls return `409`.
2. **`GET /api/reports/daily?date=YYYY-MM-DD`**
   - Missing, blank, or invalid calendar date -> `400`.
   - Capacity for `date` (`status = BOOKED` only):
     - `small`: `{ used, available (4 - used), capacity: 4 }`
     - `large`: `{ used, available (4 - used), capacity: 4 }`
   - Revenue for `date` (`status = COMPLETED` with `checkInDate == date`):
     - `completedCount`, `baseRevenue` (sum `totalPrice`), `rescheduleFeeRevenue` (sum `totalFee`), `totalDiscount` (sum `discount`), `netRevenue` (sum `finalAmount`).

## 4. Out of Scope (Phạm vi không làm)
- Authentication, user accounts, or role-based access control (internal single-clinic app).
- Deleting stays permanently from the database.
- Multi-day overlapping capacity tracking (spec explicitly defines capacity per `checkInDate` with `BOOKED` status).
- Additional loyalty codes beyond `PAW10`, partial payments, or refunds.
- Editing `sample-agent.diff` or touching `.env`.
