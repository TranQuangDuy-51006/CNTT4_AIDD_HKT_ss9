# PHIẾU NỘP BÀI – HACKATHON 01 (150 PHÚT)

- **Mã đề:** 01
- **Họ và tên:** Nguyễn Quốc Hưng
- **Lớp:** CNTT4
- **Link repository GitHub:** https://github.com/QuocHuwng/CNTT4_AIDD_Session09
- **Hệ điều hành:** Windows
- **Phiên bản Java, Gradle, Node:** Java 17.0.18 (Temurin toolchain; host OpenJDK 21.0.10), Gradle 8.14.3, Node v22.18.0 / npm 10.9.3

---

## 1. Tóm tắt quy trình AI-Driven & Tài liệu trong repository
Liệt kê đường dẫn các tệp quy ước, phân tích/đặc tả và kế hoạch bạn đã tạo trong repository:

```text
1. .agents/rules/pawcare-rules.md
   - Quy ước cụ thể và kiểm chứng được: cấm mở/commit .env, không sửa sample-agent.diff,
     parse ngày chặt (ResolverStyle.STRICT), tách sức chứa 4 chỗ riêng SMALL/LARGE,
     định dạng lỗi JSON { "error": "..." }, kỷ luật commit và kiểm chứng chạy thật.

2. docs/requirements-and-edge-cases.md
   - Đặc tả chi tiết mở rộng schema MySQL (bảng stays + reschedule_logs), hợp đồng API,
     toàn bộ trường hợp biên (400/404/409) của Vấn đề 1-3 và mục Phạm vi không làm (Out of Scope).

3. docs/implementation-plan.md
   - Kế hoạch chia 5 bước tuần tự (Git baseline & docs -> Backend P1 -> Backend P2-P3 & unit tests
     -> Frontend React & npm run build -> Kiểm chứng End-to-End thật với MySQL & hoàn thiện submission.md),
     mỗi bước kèm tiêu chí kiểm chứng cụ thể.
```

---

## 2. Bằng chứng chạy thật – Vấn đề 1 (Quản lý đơn cốt lõi: Danh sách, Lọc, Tạo đơn, Huỷ đơn)
Dán đầu vào và kết quả chạy thực tế (cả ca thành công lẫn ca lỗi biên như tìm `" milo "`, trạng thái sai, đầy 4 chuồng, huỷ đơn đã huỷ):

```text
# Khởi tạo dữ liệu mẫu MySQL (database/init.sql) và khởi chạy Backend với PAWCARE_TODAY=2026-12-20
GET /api/health => HTTP 200
  {"today": "2026-12-20", "ok": true}

# 1. Xem danh sách toàn bộ 9 đơn mẫu (sắp xếp tăng dần theo id)
GET /api/stays => HTTP 200
  Trả về 9 đơn với id = [1, 2, 3, 4, 5, 6, 7, 8, 9] (Milo, Bong, Lucky, Kiki, Max, Su, Bi, Na, Xoai).

# 2. Lọc theo tên thú cưng " milo " (cắt khoảng trắng 2 đầu, không phân biệt hoa thường)
GET /api/stays?petName=%20milo%20 => HTTP 200
  [{"id": 1, "petName": "Milo", "ownerName": "Nguyen Minh Anh", "kennelType": "SMALL", "checkInDate": "2026-12-25", "nights": 2, "totalPrice": 400000, "status": "BOOKED", "rescheduleCount": 0, "totalFee": 0, "discount": 0, "finalAmount": null, "loyaltyCode": null}]

# 3. Lọc theo trạng thái hợp lệ (BOOKED) và trạng thái sai (UNKNOWN -> 400)
GET /api/stays?status=BOOKED => HTTP 200 (trả về 7 đơn BOOKED: id 1, 2, 3, 6, 7, 8, 9)
GET /api/stays?status=UNKNOWN => HTTP 400
  {"error": "Invalid status filter. Allowed values: BOOKED, CANCELLED, COMPLETED"}

# 4. Tạo đơn mới hợp lệ (LARGE 3 đêm = 750.000 VND)
POST /api/stays body={"petName": "Coco", "ownerName": "Le Minh", "kennelType": "LARGE", "checkInDate": "2026-12-24", "nights": 3} => HTTP 201
  {"id": 10, "petName": "Coco", "ownerName": "Le Minh", "kennelType": "LARGE", "checkInDate": "2026-12-24", "nights": 3, "totalPrice": 750000, "status": "BOOKED", "rescheduleCount": 0, "totalFee": 0, "discount": 0, "finalAmount": null, "loyaltyCode": null}

# 5. Các ca lỗi biên khi tạo đơn (ngày không tồn tại 2026-02-31, ngày quá khứ, số đêm > 30 -> 400; đầy 4 chuồng SMALL ngày 2026-12-26 -> 409)
POST /api/stays body={"petName": "Test", "ownerName": "Owner", "kennelType": "SMALL", "checkInDate": "2026-02-31", "nights": 2} => HTTP 400
  {"error": "checkInDate must be a valid calendar date in YYYY-MM-DD format"}
POST /api/stays body={"petName": "Test", "ownerName": "Owner", "kennelType": "SMALL", "checkInDate": "2026-12-19", "nights": 2} => HTTP 400
  {"error": "checkInDate cannot be before today (2026-12-20)"}
POST /api/stays body={"petName": "Test", "ownerName": "Owner", "kennelType": "SMALL", "checkInDate": "2026-12-24", "nights": 31} => HTTP 400
  {"error": "nights must be an integer between 1 and 30"}
POST /api/stays body={"petName": "FullPet", "ownerName": "Owner", "kennelType": "SMALL", "checkInDate": "2026-12-26", "nights": 1} => HTTP 409
  {"error": "No available SMALL kennels on 2026-12-26 (max 4)"}

# 6. Huỷ đơn BOOKED (giữ dòng dữ liệu trong MySQL), chặn huỷ CANCELLED/COMPLETED (409), đơn không tồn tại (404)
POST /api/stays/10/cancel => HTTP 200
  {"id": 10, "petName": "Coco", "ownerName": "Le Minh", "kennelType": "LARGE", "checkInDate": "2026-12-24", "nights": 3, "totalPrice": 750000, "status": "CANCELLED", "rescheduleCount": 0, "totalFee": 0, "discount": 0, "finalAmount": null, "loyaltyCode": null}
POST /api/stays/4/cancel => HTTP 409
  {"error": "Only BOOKED stays can be cancelled"}
POST /api/stays/5/cancel => HTTP 409
  {"error": "Only BOOKED stays can be cancelled"}
POST /api/stays/999/cancel => HTTP 404
  {"error": "Stay not found"}
```

---

## 3. Bằng chứng chạy thật – Vấn đề 2 (Đổi ngày nhận chuồng & Lịch sử đổi lịch)
Dán đầu vào và kết quả chạy thực tế (phí 0%, phí 15%, phí 30%, chặn lần 3, chặn đầy 4 chỗ cùng loại, lịch sử đổi):

```text
# 1. Phí 0% (báo trước >= 3 ngày): Đơn #1 Milo (2026-12-25, báo trước 5 ngày) đổi lần 1 & lần 2 -> chặn lần 3 (409)
POST /api/stays/1/reschedule body={"newDate": "2026-12-27"} => HTTP 200
  {"stay": {"id": 1, "petName": "Milo", "checkInDate": "2026-12-27", "rescheduleCount": 1, "totalFee": 0, ...}, "fee": 0, "history": [{"id": 1, "stayId": 1, "oldDate": "2026-12-25", "newDate": "2026-12-27", "daysBefore": 5, "fee": 0, "rescheduledOn": "2026-12-20"}]}
POST /api/stays/1/reschedule body={"newDate": "2026-12-28"} => HTTP 200
  {"stay": {"id": 1, "petName": "Milo", "checkInDate": "2026-12-28", "rescheduleCount": 2, "totalFee": 0, ...}, "fee": 0, "history": [2 bản ghi]}
POST /api/stays/1/reschedule body={"newDate": "2026-12-30"} => HTTP 409
  {"error": "Maximum reschedule limit (2) reached"}

# 2. Phí 15% (báo trước 1-2 ngày): Đơn #2 Bong (2026-12-22, báo trước 2 ngày, totalPrice=600000) -> fee=90000
POST /api/stays/2/reschedule body={"newDate": "2026-12-29"} => HTTP 200
  {"stay": {"id": 2, "petName": "Bong", "checkInDate": "2026-12-29", "totalPrice": 600000, "rescheduleCount": 1, "totalFee": 90000, ...}, "fee": 90000, "history": [{"id": 3, "stayId": 2, "oldDate": "2026-12-22", "newDate": "2026-12-29", "daysBefore": 2, "fee": 90000, "rescheduledOn": "2026-12-20"}]}

# 3. Phí 30% (đổi ngay trong ngày nhận, 0 ngày) & tách riêng sức chứa LARGE/SMALL:
#    Đơn #3 Lucky (LARGE, 2026-12-20, totalPrice=500000) đổi sang 2026-12-26 (ngày đã đầy 4/4 SMALL nhưng LARGE còn 4 chỗ) -> thành công, fee=150000
POST /api/stays/3/reschedule body={"newDate": "2026-12-26"} => HTTP 200
  {"stay": {"id": 3, "petName": "Lucky", "kennelType": "LARGE", "checkInDate": "2026-12-26", "rescheduleCount": 1, "totalFee": 150000, ...}, "fee": 150000, "history": [{"id": 4, "stayId": 3, "oldDate": "2026-12-20", "newDate": "2026-12-26", "daysBefore": 0, "fee": 150000, "rescheduledOn": "2026-12-20"}]}

# 4. Chặn đầy 4 chỗ cùng loại SMALL trên 2026-12-26 -> 409
POST /api/stays/2/reschedule body={"newDate": "2026-12-26"} => HTTP 409
  {"error": "No available SMALL kennels on 2026-12-26 (max 4)"}

# 5. Chặn ngày không hợp lệ / quá khứ / trùng ngày cũ (400) và trạng thái CANCELLED/COMPLETED (409)
POST /api/stays/2/reschedule body={"newDate": "2026-02-31"} => HTTP 400
  {"error": "newDate must be a valid calendar date in YYYY-MM-DD format"}
POST /api/stays/2/reschedule body={"newDate": "2026-12-19"} => HTTP 400
  {"error": "newDate cannot be before today (2026-12-20)"}
POST /api/stays/2/reschedule body={"newDate": "2026-12-29"} => HTTP 400
  {"error": "newDate must be different from current checkInDate"}
POST /api/stays/4/reschedule body={"newDate": "2026-12-29"} => HTTP 409
  {"error": "Only BOOKED stays can be rescheduled"}
POST /api/stays/5/reschedule body={"newDate": "2026-12-29"} => HTTP 409
  {"error": "Only BOOKED stays can be rescheduled"}

# 6. Truy vấn lịch sử đổi lịch lưu bền vững trong MySQL (bảng reschedule_logs)
GET /api/stays/2/reschedules => HTTP 200
  [{"id": 3, "stayId": 2, "oldDate": "2026-12-22", "newDate": "2026-12-29", "daysBefore": 2, "fee": 90000, "rescheduledOn": "2026-12-20"}]
```

---

## 4. Bằng chứng chạy thật – Vấn đề 3 (Hoàn tất đơn với PAW10 & Báo cáo theo ngày)
Dán đầu vào và kết quả chạy thực tế (hoàn tất đơn #2 có PAW10, từ chối mã sai/đơn 1 đêm, báo cáo ngày 2026-12-29 & 2026-12-26):

```text
# 1. Hoàn tất đơn #2 Bong (3 đêm, totalPrice=600000, totalFee=90000) với PAW10 -> discount=60000, finalAmount=630000
POST /api/stays/2/complete body={"loyaltyCode": "PAW10"} => HTTP 200
  {"id": 2, "petName": "Bong", "ownerName": "Tran Quoc Bao", "kennelType": "SMALL", "checkInDate": "2026-12-29", "nights": 3, "totalPrice": 600000, "status": "COMPLETED", "rescheduleCount": 1, "totalFee": 90000, "discount": 60000, "finalAmount": 630000, "loyaltyCode": "PAW10"}

# 2. Từ chối PAW10 cho đơn dưới 2 đêm (#6 Su, 1 đêm) và mã sai (SALE50) -> 400
POST /api/stays/6/complete body={"loyaltyCode": "PAW10"} => HTTP 400
  {"error": "Loyalty code PAW10 requires at least 2 nights"}
POST /api/stays/6/complete body={"loyaltyCode": "SALE50"} => HTTP 400
  {"error": "Invalid loyalty code"}

# 3. Kiểm tra mức trần giảm giá 100.000 VND của PAW10 (tạo đơn #11 Rex LARGE 6 đêm = 1.500.000 VND -> 10% = 150.000 bị giới hạn còn 100.000)
POST /api/stays/11/complete body={"loyaltyCode": "PAW10"} => HTTP 200
  {"id": 11, "petName": "Rex", "kennelType": "LARGE", "checkInDate": "2026-12-30", "nights": 6, "totalPrice": 1500000, "status": "COMPLETED", "totalFee": 0, "discount": 100000, "finalAmount": 1400000, "loyaltyCode": "PAW10"}

# 4. Chặn đổi lịch / huỷ sau khi đơn đã COMPLETED -> 409
POST /api/stays/2/reschedule body={"newDate": "2026-12-30"} => HTTP 409
  {"error": "Only BOOKED stays can be rescheduled"}
POST /api/stays/2/cancel => HTTP 409
  {"error": "Only BOOKED stays can be cancelled"}

# 5. Báo cáo công suất và doanh thu theo ngày (2026-12-29 & 2026-12-26) và lỗi thiếu/sai ngày (400)
GET /api/reports/daily?date=2026-12-29 => HTTP 200
  {"date": "2026-12-29", "small": {"used": 0, "available": 4, "capacity": 4}, "large": {"used": 0, "available": 4, "capacity": 4}, "completedCount": 1, "baseRevenue": 600000, "rescheduleFeeRevenue": 90000, "totalDiscount": 60000, "netRevenue": 630000}

GET /api/reports/daily?date=2026-12-26 => HTTP 200
  {"date": "2026-12-26", "small": {"used": 4, "available": 0, "capacity": 4}, "large": {"used": 1, "available": 3, "capacity": 4}, "completedCount": 0, "baseRevenue": 0, "rescheduleFeeRevenue": 0, "totalDiscount": 0, "netRevenue": 0}

GET /api/reports/daily => HTTP 400
  {"error": "date is required (YYYY-MM-DD)"}
GET /api/reports/daily?date=2026-02-31 => HTTP 400
  {"error": "date must be a valid calendar date in YYYY-MM-DD format"}
```

---

## 5. Phản biện mã agent – Vấn đề 4 (`sample-agent.diff`)

| STT | Vị trí / Đoạn mã lỗi | Hậu quả khi chạy thực tế | Cách sửa đúng |
|---|---|---|---|
| 1 | `StayService.java` – hàm `cancelStay(Long stayId)` (dòng 9–11 trong diff): Agent đã **xoá bỏ khối kiểm tra trạng thái** `if (stay.getStatus() != StayStatus.BOOKED) { throw new ApiException(HttpStatus.CONFLICT, ...); }`. | Đơn đã ở trạng thái `COMPLETED` (khách đã đón thú cưng và thanh toán) hoặc đã `CANCELLED` vẫn bị chuyển sang `CANCELLED` thay vì trả về HTTP 409. Việc huỷ được đơn `COMPLETED` làm sai lệch toàn bộ báo cáo doanh thu ngày (mất doanh thu thực thu đã chốt) và phá vỡ vòng đời trạng thái đơn. | Khôi phục điều kiện kiểm tra ngay sau khi tìm thấy đơn: `if (stay.getStatus() != StayStatus.BOOKED) { throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be cancelled"); }` trước khi gán `StayStatus.CANCELLED`. |
| 2 | `StayService.java` – hàm `rescheduleStay(...)` (dòng 27 trong diff): `long usedCapacity = stayRepository.countByCheckInDateAndStatus(newDate, StayStatus.BOOKED);` **không lọc theo `kennelType`** của đơn đang đổi. | Hệ thống gộp chung sức chứa của chuồng `SMALL` và `LARGE` vào cùng một giới hạn 4 chỗ thay vì 4 chỗ riêng cho mỗi loại. Ví dụ: ngày `2026-12-26` đã có 4 đơn `SMALL` và 0 đơn `LARGE`, nếu đổi đơn `LARGE` (như đơn #3 Lucky) sang `2026-12-26` sẽ bị từ chối oan (409) dù cả 4 chuồng `LARGE` đang trống, gây mất khách. | Đổi truy vấn đếm sức chứa sang lọc theo cả loại chuồng: `stayRepository.countByCheckInDateAndKennelTypeAndStatus(newDate, stay.getKennelType(), StayStatus.BOOKED)` và so sánh `>= MAX_CAPACITY_PER_TYPE`. |
| 3 | `StayService.java` – hàm `rescheduleStay(...)` (dòng 32–35 trong diff): `long daysBefore = ChronoUnit.DAYS.between(stay.getCheckInDate(), newDate);` tính sai mốc ngày báo trước (lấy khoảng cách từ ngày nhận cũ đến ngày nhận mới thay vì từ `TODAY` đến ngày nhận cũ). *(Ngoài ra hàm này còn bỏ sót kiểm tra `newDate < today`, `newDate == oldDate`, `daysBefore < 0` và không lưu lịch sử vào `reschedule_logs` mà trả về `List.of()`).* | Phí đổi lịch bị tính hoàn toàn sai lệch: (a) Khách đổi ngay trong ngày nhận (`TODAY = 2026-12-20`, như Lucky #3) sang 5 ngày sau (`2026-12-25`) có `daysBefore = 5` nên được miễn phí (0 VND) thay vì phải đóng 30% (150.000 VND) → thất thoát doanh thu; (b) Khách báo trước 5 ngày (`2026-12-25` → `2026-12-26`) có `daysBefore = 1` nên bị thu oan 15% thay vì 0 VND → gây bức xúc khách hàng; (c) Đơn quá hạn (`oldDate < TODAY`) không bị chặn 409 và lịch sử đổi bị mất trắng sau khi tải lại trang. | Tính đúng số ngày báo trước từ `today`: `long daysBefore = ChronoUnit.DAYS.between(today, stay.getCheckInDate());`. Chặn `daysBefore < 0` bằng HTTP 409; kiểm tra `newDate.isBefore(today)` và `newDate.equals(stay.getCheckInDate())` trả 400; áp đúng 3 mức phí (`>= 3`: 0%, `1..2`: 15%, `0`: 30%) và lưu bản ghi `RescheduleLog` vào MySQL rồi trả về danh sách `history` thật. |

---

## 6. Rà soát thay đổi, Build React & Lịch sử Git
Dán kết quả `git log --oneline`, `git diff --stat` (hoặc `git log --stat -n 3`), `git status` và kết quả `npm run build` ở `frontend/`:

```text
# 1. Frontend production build (cd pawcare-clinic/frontend; npm run build)
> pawcare-frontend@1.0.0 build
> vite build

vite v5.4.21 building for production...
✓ 31 modules transformed.
dist/index.html                   0.42 kB │ gzip:  0.29 kB
dist/assets/index-NTzSievC.css    1.95 kB │ gzip:  0.77 kB
dist/assets/index-DadXjK6f.js   152.79 kB │ gzip: 48.86 kB
✓ built in 720ms

# 2. Backend unit tests (gradle test)
BUILD SUCCESSFUL in 21s (StayServiceTest: all tests passed)

# 3. Git history (git log --oneline)
2638842 feat(frontend): connect React UI to stay management, reschedule, complete, and daily report APIs
c321fa4 feat(backend): implement stay management, reschedule, complete, and daily report APIs
bc30566 docs: add project rules, requirements spec, and implementation plan
fb2ee59 chore: initial starter-kit baseline
(+ commit cuối cập nhật submission.md & .gitignore)

# 4. Rà soát git diff --stat fb2ee59..HEAD (không sửa sample-agent.diff, không động tới .env)
 .agents/rules/pawcare-rules.md                     |  38 ++
 docs/implementation-plan.md                        |  35 ++
 docs/requirements-and-edge-cases.md                |  95 +++++
 .../com/pawcare/controller/ReportController.java   |  25 ++
 .../com/pawcare/controller/StayController.java     |  66 +++
 .../java/com/pawcare/dto/CompleteStayRequest.java  |   3 +
 .../java/com/pawcare/dto/CreateStayRequest.java    |   8 +
 .../java/com/pawcare/dto/DailyReportResponse.java  |  16 +
 .../java/com/pawcare/dto/RescheduleRequest.java    |   3 +
 .../java/com/pawcare/dto/RescheduleResponse.java   |   7 +
 .../main/java/com/pawcare/entity/KennelType.java   |  16 +
 .../java/com/pawcare/entity/RescheduleLog.java     | 109 +++++
 .../src/main/java/com/pawcare/entity/Stay.java     | 164 +++++++
 .../main/java/com/pawcare/entity/StayStatus.java   |   7 +
 .../java/com/pawcare/exception/ApiException.java   |  16 +
 .../pawcare/exception/GlobalExceptionHandler.java  |  29 ++
 .../repository/RescheduleLogRepository.java        |   9 +
 .../com/pawcare/repository/StayRepository.java     |  17 +
 .../main/java/com/pawcare/service/DateParser.java  |  29 ++
 .../java/com/pawcare/service/ReportService.java    |  66 +++
 .../main/java/com/pawcare/service/StayService.java | 260 ++++++++++++
 .../java/com/pawcare/service/StayServiceTest.java  | 242 +++++++++++
 pawcare-clinic/frontend/src/App.jsx                | 472 ++++++++++++++++++---
 pawcare-clinic/frontend/src/styles.css             |  68 ++-
 24 files changed, 1740 insertions(+), 60 deletions(-)

# 5. git status (sạch, không chứa .env, backend/build/, backend/.gradle/, frontend/node_modules/)
nothing to commit, working tree clean
```
