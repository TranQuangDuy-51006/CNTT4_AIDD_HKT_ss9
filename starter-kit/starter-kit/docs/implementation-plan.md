# PawCare Clinic – Implementation & Verification Plan

## Step 1: Git Baseline & AI-Driven Documentation
- **Work**: Initialize Git repo at repository root, confirm `.env` is ignored, create baseline commit, then add project rules (`.agents/rules/pawcare-rules.md`), requirements/edge-case spec (`docs/requirements-and-edge-cases.md`), and this plan (`docs/implementation-plan.md`).
- **Verification**: `git log --oneline` shows baseline commit; `git status` does not list `.env`.

## Step 2: Backend Foundation & Problem 1 (Core Stay Management)
- **Work**:
  - Implement enums `KennelType`, `StayStatus`; entities `Stay`, `RescheduleLog`.
  - Implement `StayRepository`, `RescheduleLogRepository`.
  - Implement `ApiException` and `GlobalExceptionHandler` returning `{ "error": "..." }` for `400`/`404`/`409` and malformed JSON.
  - Implement `StayService` and `StayController` for `GET /api/stays`, `POST /api/stays`, `POST /api/stays/{id}/cancel`.
- **Verification**: Compile & run automated unit/service tests covering trimmed search, invalid status `400`, invalid date `2026-02-31` `400`, capacity limit `409`, and soft-cancel `409` on already-cancelled stays.

## Step 3: Backend Problem 2 & Problem 3 (Reschedule, Complete, Daily Report)
- **Work**:
  - Implement `POST /api/stays/{id}/reschedule` and `GET /api/stays/{id}/reschedules` with strict date validation, notice-based fee tiers (`0%`, `15%`, `30%`, `<0` -> `409`), max 2 reschedules, per-type capacity check, and `reschedule_logs` persistence.
  - Implement `POST /api/stays/{id}/complete` with `PAW10` validation (`>= 2` nights, 10% capped at `100,000 VND`) and `finalAmount = totalPrice + totalFee - discount`.
  - Implement `GET /api/reports/daily?date=YYYY-MM-DD` in `ReportService` & `ReportController`.
- **Verification**: `gradle test` passes all unit tests covering all fee tiers, 3rd reschedule `409`, full-capacity `409`, `PAW10` cap & rejection, and daily report math.

## Step 4: Frontend React Integration & Build
- **Work**:
  - Wire `frontend/src/App.jsx` and `frontend/src/styles.css` to all Backend APIs:
    - Create stay form, list + filter by pet name and status.
    - Inline/modal actions for Cancel, Reschedule (with fee feedback & history viewer), and Complete (with optional `loyaltyCode`).
    - Daily Capacity & Revenue Report panel showing `SMALL`/`LARGE` used/available and 4 revenue metrics + completed count.
- **Verification**: `npm install` and `npm run build` succeed with zero errors.

## Step 5: Live End-to-End Verification & `submission.md`
- **Work**:
  - Load `database/init.sql` into MySQL `pawcare_db`.
  - Run Backend with `PAWCARE_TODAY=2026-12-20` and execute real HTTP test scenarios for Problems 1, 2, 3 (both happy paths and edge-case errors).
  - Verify persistence across reload and document exact inputs/outputs + Problem 4 critique (`sample-agent.diff`) in `submission.md`.
- **Verification**: All recorded outputs in `submission.md` match live execution against MySQL; `git status` is clean and `git diff --stat` contains only intended files.
