# PawCare Clinic – AI-Driven Project Rules & Conventions

These rules govern all code, database, API, and Git changes in this repository. Every rule is concrete and directly verifiable.

## 1. Security & Forbidden Files
- **NEVER** open, print, log, or commit `pawcare-clinic/.env`.
- **NEVER** modify `sample-agent.diff`.
- **NEVER** commit build artifacts or dependencies (`backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, `frontend/dist/`).
- **NEVER** hardcode database credentials in source files; read `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `PAWCARE_TODAY` from environment variables via `application.properties`.

## 2. System Date & Seed Data
- Default system date is `TODAY = 2026-12-20` via `PAWCARE_TODAY` (`pawcare.today` property). Do not change this default.
- Do not alter the 9 seed rows in `pawcare-clinic/database/init.sql`. Schema extensions must remain compatible with reloading `database/init.sql` followed by `spring.jpa.hibernate.ddl-auto=update` (new non-null columns on `stays` must declare `DEFAULT 0`).

## 3. Naming & Architecture
- All new files, classes, methods, variables, endpoints, and DB columns must use meaningful English names.
- Backend layers under `com.pawcare`:
  - `entity/`: JPA entities (`Stay`, `RescheduleLog`, `KennelType`, `StayStatus`)
  - `repository/`: Spring Data JPA repositories
  - `service/`: Business logic (`StayService`, `ReportService`)
  - `controller/`: REST controllers (`StayController`, `ReportController`, `HealthController`)
  - `dto/`: Request/Response records
  - `exception/`: `ApiException` and `GlobalExceptionHandler`
- All API error responses must return JSON `{ "error": "<clear message>" }` with exact HTTP status codes (`400`, `404`, `409`).

## 4. Core Business Invariants (Verifiable)
- Strict calendar date parsing: use `DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT)` so invalid dates like `2026-02-31` return `400`.
- Kennel capacity: max `4` `BOOKED` stays per `checkInDate` per `kennelType` (`SMALL` and `LARGE` counted independently).
- Reschedule notice period: `daysBefore = ChronoUnit.DAYS.between(today, stay.getCheckInDate())` (never between old date and new date).
- Reschedule fees: `>= 3` days -> `0%`; `1..2` days -> `round(totalPrice * 0.15)`; `0` days -> `round(totalPrice * 0.30)`; `< 0` days -> `409`.
- Loyalty code `PAW10`: requires `nights >= 2`, discount `min(round(totalPrice * 0.10), 100000)`. Any other non-blank code or `nights < 2` -> `400`.
- `finalAmount = totalPrice + totalFee - discount`.
- Cancel is soft-status only (`status = CANCELLED`); never delete rows from `stays`.

## 5. Verification & Git Discipline
- Before claiming any task complete, run real commands and inspect real output (`gradle test`, live HTTP requests against MySQL-backed server, `npm run build` in `frontend/`).
- Keep commits atomic and progressive (`>= 3` commits after the initial baseline commit).
- Verify `git status` is clean and review `git diff --stat` before finalizing.
