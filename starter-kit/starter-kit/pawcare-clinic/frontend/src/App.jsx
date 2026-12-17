import { useCallback, useEffect, useState } from "react";

const INITIAL_FORM = {
  petName: "",
  ownerName: "",
  kennelType: "SMALL",
  checkInDate: "2026-12-24",
  nights: 2,
};

function formatVnd(amount) {
  if (amount === null || amount === undefined) return "-";
  return `${Number(amount).toLocaleString("vi-VN")} VND`;
}

async function apiRequest(url, options = {}) {
  const res = await fetch(url, {
    headers: { "Content-Type": "application/json", ...(options.headers || {}) },
    ...options,
  });
  const text = await res.text();
  let data = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = { error: text || "Phản hồi không hợp lệ từ máy chủ." };
  }
  if (!res.ok) {
    throw new Error(data?.error || `Lỗi HTTP ${res.status}`);
  }
  return data;
}

export default function App() {
  const [today, setToday] = useState("...");
  const [stays, setStays] = useState([]);
  const [loadingStays, setLoadingStays] = useState(false);

  const [form, setForm] = useState(INITIAL_FORM);
  const [statusFilter, setStatusFilter] = useState("");
  const [petNameFilter, setPetNameFilter] = useState("");

  // Reschedule modal/panel state
  const [rescheduleTarget, setRescheduleTarget] = useState(null);
  const [rescheduleDate, setRescheduleDate] = useState("");

  // Complete modal/panel state
  const [completeTarget, setCompleteTarget] = useState(null);
  const [loyaltyCode, setLoyaltyCode] = useState("");

  // Reschedule history panel state
  const [historyStay, setHistoryStay] = useState(null);
  const [historyLogs, setHistoryLogs] = useState([]);

  // Daily report state
  const [reportDate, setReportDate] = useState("2026-12-26");
  const [report, setReport] = useState(null);

  const [banner, setBanner] = useState(null);

  const fetchStays = useCallback(async (petName = petNameFilter, status = statusFilter) => {
    setLoadingStays(true);
    try {
      const params = new URLSearchParams();
      if (petName) params.set("petName", petName);
      if (status) params.set("status", status);
      const query = params.toString() ? `?${params.toString()}` : "";
      const data = await apiRequest(`/api/stays${query}`);
      setStays(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setLoadingStays(false);
    }
  }, [petNameFilter, statusFilter]);

  const fetchDailyReport = useCallback(async (date = reportDate) => {
    try {
      const params = new URLSearchParams();
      if (date) params.set("date", date);
      const data = await apiRequest(`/api/reports/daily?${params.toString()}`);
      setReport(data);
    } catch (err) {
      setReport(null);
      setBanner({ type: "err", text: err.message });
    }
  }, [reportDate]);

  useEffect(() => {
    fetch("/api/health")
      .then((res) => res.json())
      .then((data) => setToday(data.today || "2026-12-20"))
      .catch(() => setBanner({ type: "err", text: "Chưa kết nối được Backend tại cổng 8080." }));
    fetchStays("", "");
    fetchDailyReport("2026-12-26");
  }, []);

  async function handleCreateStay(e) {
    e.preventDefault();
    setBanner(null);
    try {
      const created = await apiRequest("/api/stays", {
        method: "POST",
        body: JSON.stringify({
          petName: form.petName,
          ownerName: form.ownerName,
          kennelType: form.kennelType,
          checkInDate: form.checkInDate,
          nights: Number(form.nights),
        }),
      });
      setBanner({
        type: "ok",
        text: `Đã tạo đơn #${created.id} cho ${created.petName} (${created.kennelType}, tổng ${formatVnd(created.totalPrice)}).`,
      });
      setForm(INITIAL_FORM);
      await fetchStays();
      await fetchDailyReport();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleCancelStay(stay) {
    setBanner(null);
    try {
      const updated = await apiRequest(`/api/stays/${stay.id}/cancel`, {
        method: "POST",
      });
      setBanner({
        type: "ok",
        text: `Đã huỷ đơn #${updated.id} (${updated.petName}). Trạng thái: ${updated.status}.`,
      });
      await fetchStays();
      await fetchDailyReport();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openReschedule(stay) {
    setCompleteTarget(null);
    setRescheduleTarget(stay);
    setRescheduleDate(stay.checkInDate);
    setBanner(null);
  }

  async function handleRescheduleSubmit(e) {
    e.preventDefault();
    if (!rescheduleTarget) return;
    setBanner(null);
    try {
      const result = await apiRequest(`/api/stays/${rescheduleTarget.id}/reschedule`, {
        method: "POST",
        body: JSON.stringify({ newDate: rescheduleDate }),
      });
      setBanner({
        type: "ok",
        text: `Đã đổi lịch đơn #${result.stay.id} (${result.stay.petName}) sang ${result.stay.checkInDate}. Phí lần đổi này: ${formatVnd(result.fee)}.`,
      });
      setHistoryStay(result.stay);
      setHistoryLogs(result.history || []);
      setRescheduleTarget(null);
      await fetchStays();
      await fetchDailyReport();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleViewHistory(stay) {
    setBanner(null);
    try {
      const logs = await apiRequest(`/api/stays/${stay.id}/reschedules`);
      setHistoryStay(stay);
      setHistoryLogs(logs);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openComplete(stay) {
    setRescheduleTarget(null);
    setCompleteTarget(stay);
    setLoyaltyCode("");
    setBanner(null);
  }

  async function handleCompleteSubmit(e) {
    e.preventDefault();
    if (!completeTarget) return;
    setBanner(null);
    try {
      const updated = await apiRequest(`/api/stays/${completeTarget.id}/complete`, {
        method: "POST",
        body: JSON.stringify({ loyaltyCode: loyaltyCode.trim() || null }),
      });
      setBanner({
        type: "ok",
        text: `Đã hoàn tất đơn #${updated.id} (${updated.petName}). Giảm giá: ${formatVnd(updated.discount)}, Thực thu: ${formatVnd(updated.finalAmount)}.`,
      });
      setCompleteTarget(null);
      setLoyaltyCode("");
      await fetchStays();
      await fetchDailyReport();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  return (
    <div>
      <h1>PawCare - Quản lý lịch lưu trú thú cưng</h1>
      <div className="meta">Ngày hệ thống (TODAY): {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo đơn lưu trú mới</h3>
        <form className="form-grid" onSubmit={handleCreateStay}>
          <input
            placeholder="Tên thú cưng"
            value={form.petName}
            onChange={(e) => setForm({ ...form, petName: e.target.value })}
            required
          />
          <input
            placeholder="Tên chủ nuôi"
            value={form.ownerName}
            onChange={(e) => setForm({ ...form, ownerName: e.target.value })}
            required
          />
          <select
            value={form.kennelType}
            onChange={(e) => setForm({ ...form, kennelType: e.target.value })}
          >
            <option value="SMALL">Chuồng SMALL (200.000/đêm)</option>
            <option value="LARGE">Chuồng LARGE (250.000/đêm)</option>
          </select>
          <input
            type="date"
            value={form.checkInDate}
            onChange={(e) => setForm({ ...form, checkInDate: e.target.value })}
            required
          />
          <input
            type="number"
            min="1"
            max="30"
            value={form.nights}
            onChange={(e) => setForm({ ...form, nights: e.target.value })}
            required
          />
          <button type="submit">Đặt lịch</button>
        </form>
      </div>

      {rescheduleTarget && (
        <div className="card highlight-card">
          <h3>
            Đổi ngày nhận chuồng – Đơn #{rescheduleTarget.id} ({rescheduleTarget.petName}, hiện tại:{" "}
            {rescheduleTarget.checkInDate})
          </h3>
          <form className="filter-row" onSubmit={handleRescheduleSubmit}>
            <input
              type="date"
              value={rescheduleDate}
              onChange={(e) => setRescheduleDate(e.target.value)}
              required
            />
            <button type="submit">Xác nhận đổi lịch</button>
            <button
              type="button"
              className="secondary"
              onClick={() => setRescheduleTarget(null)}
            >
              Đóng
            </button>
          </form>
        </div>
      )}

      {completeTarget && (
        <div className="card highlight-card">
          <h3>
            Hoàn tất đơn & Thanh toán – Đơn #{completeTarget.id} ({completeTarget.petName},{" "}
            {completeTarget.nights} đêm)
          </h3>
          <form className="filter-row" onSubmit={handleCompleteSubmit}>
            <input
              placeholder="Mã ưu đãi (tuỳ chọn, VD: PAW10)"
              value={loyaltyCode}
              onChange={(e) => setLoyaltyCode(e.target.value)}
            />
            <button type="submit">Xác nhận hoàn tất</button>
            <button
              type="button"
              className="secondary"
              onClick={() => setCompleteTarget(null)}
            >
              Đóng
            </button>
          </form>
        </div>
      )}

      <div className="card">
        <h3>Danh sách đơn lưu trú</h3>
        <div className="filter-row">
          <input
            placeholder="Tìm theo tên thú cưng..."
            value={petNameFilter}
            onChange={(e) => setPetNameFilter(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === "Enter") fetchStays(petNameFilter, statusFilter);
            }}
          />
          <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            <option value="BOOKED">BOOKED</option>
            <option value="CANCELLED">CANCELLED</option>
            <option value="COMPLETED">COMPLETED</option>
          </select>
          <button type="button" onClick={() => fetchStays(petNameFilter, statusFilter)}>
            Lọc
          </button>
          <button
            type="button"
            className="secondary"
            onClick={() => {
              setPetNameFilter("");
              setStatusFilter("");
              fetchStays("", "");
            }}
          >
            Xoá lọc
          </button>
        </div>

        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>ID</th>
                <th>Thú cưng</th>
                <th>Chủ nuôi</th>
                <th>Chuồng</th>
                <th>Ngày nhận</th>
                <th>Số đêm</th>
                <th>Tổng tiền</th>
                <th>Phí đổi</th>
                <th>Giảm giá</th>
                <th>Thực thu</th>
                <th>Lần đổi</th>
                <th>Trạng thái</th>
                <th>Thao tác</th>
              </tr>
            </thead>
            <tbody>
              {loadingStays ? (
                <tr>
                  <td colSpan="13">Đang tải danh sách đơn...</td>
                </tr>
              ) : stays.length === 0 ? (
                <tr>
                  <td colSpan="13">Không có đơn lưu trú phù hợp.</td>
                </tr>
              ) : (
                stays.map((stay) => (
                  <tr key={stay.id}>
                    <td>{stay.id}</td>
                    <td>{stay.petName}</td>
                    <td>{stay.ownerName}</td>
                    <td>{stay.kennelType}</td>
                    <td>{stay.checkInDate}</td>
                    <td>{stay.nights}</td>
                    <td>{formatVnd(stay.totalPrice)}</td>
                    <td>{formatVnd(stay.totalFee || 0)}</td>
                    <td>{formatVnd(stay.discount || 0)}</td>
                    <td>{formatVnd(stay.finalAmount)}</td>
                    <td>{stay.rescheduleCount || 0}</td>
                    <td>
                      <span className={`badge ${stay.status.toLowerCase()}`}>{stay.status}</span>
                    </td>
                    <td className="actions-cell">
                      {stay.status === "BOOKED" && (
                        <>
                          <button
                            type="button"
                            className="secondary small-btn"
                            onClick={() => openReschedule(stay)}
                          >
                            Đổi lịch
                          </button>
                          <button
                            type="button"
                            className="success small-btn"
                            onClick={() => openComplete(stay)}
                          >
                            Hoàn tất
                          </button>
                          <button
                            type="button"
                            className="small-btn"
                            onClick={() => handleCancelStay(stay)}
                          >
                            Huỷ
                          </button>
                        </>
                      )}
                      <button
                        type="button"
                        className="outline small-btn"
                        onClick={() => handleViewHistory(stay)}
                      >
                        Lịch sử
                      </button>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {historyStay && (
        <div className="card">
          <div className="card-header-row">
            <h3>
              Lịch sử đổi lịch – Đơn #{historyStay.id} ({historyStay.petName})
            </h3>
            <button
              type="button"
              className="secondary small-btn"
              onClick={() => setHistoryStay(null)}
            >
              Đóng
            </button>
          </div>
          {historyLogs.length === 0 ? (
            <p className="muted">Đơn này chưa có lần đổi lịch nào.</p>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Lần</th>
                  <th>Ngày cũ</th>
                  <th>Ngày mới</th>
                  <th>Số ngày báo trước</th>
                  <th>Phí đổi</th>
                  <th>Ngày thực hiện</th>
                </tr>
              </thead>
              <tbody>
                {historyLogs.map((log, idx) => (
                  <tr key={log.id}>
                    <td>{idx + 1}</td>
                    <td>{log.oldDate}</td>
                    <td>{log.newDate}</td>
                    <td>{log.daysBefore}</td>
                    <td>{formatVnd(log.fee)}</td>
                    <td>{log.rescheduledOn}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      <div className="card">
        <h3>Báo cáo công suất và doanh thu theo ngày</h3>
        <div className="filter-row">
          <input
            type="date"
            value={reportDate}
            onChange={(e) => setReportDate(e.target.value)}
          />
          <button type="button" onClick={() => fetchDailyReport(reportDate)}>
            Xem báo cáo
          </button>
        </div>

        {report && (
          <div className="report-grid">
            <div className="report-box">
              <div className="report-title">Công suất chuồng BOOKED ({report.date})</div>
              <p>
                <strong>SMALL:</strong> Đã dùng {report.small.used} / {report.small.capacity} (Còn
                trống: {report.small.available})
              </p>
              <p>
                <strong>LARGE:</strong> Đã dùng {report.large.used} / {report.large.capacity} (Còn
                trống: {report.large.available})
              </p>
            </div>
            <div className="report-box">
              <div className="report-title">Doanh thu đơn COMPLETED ({report.date})</div>
              <p>
                <strong>Số đơn hoàn tất:</strong> {report.completedCount}
              </p>
              <p>
                <strong>Doanh thu gốc:</strong> {formatVnd(report.baseRevenue)}
              </p>
              <p>
                <strong>Tổng phí đổi lịch:</strong> {formatVnd(report.rescheduleFeeRevenue)}
              </p>
              <p>
                <strong>Tổng giảm giá:</strong> {formatVnd(report.totalDiscount)}
              </p>
              <p>
                <strong>Doanh thu thực thu:</strong> {formatVnd(report.netRevenue)}
              </p>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
