import { useEffect, useState } from "react";
import { bookAppointment, getTherapists } from "../api.js";
import { todayString } from "../format.js";

// Sessions start on the quarter hour: "00:00", "00:15", ... "23:45"
const SLOTS = Array.from({ length: 96 }, (_, i) => {
  const h = String(Math.floor(i / 4)).padStart(2, "0");
  const m = String((i % 4) * 15).padStart(2, "0");
  return `${h}:${m}`;
});

// "15:15" -> "3:15 PM"
function slotLabel(slot) {
  const [h, m] = slot.split(":").map(Number);
  return `${((h + 11) % 12) + 1}:${String(m).padStart(2, "0")} ${h < 12 ? "AM" : "PM"}`;
}

// Times you can still pick on this date (today: only times that haven't started yet)
function slotsFor(date) {
  if (date !== todayString()) return SLOTS;
  const now = new Date();
  const minutesNow = now.getHours() * 60 + now.getMinutes();
  return SLOTS.filter((s) => {
    const [h, m] = s.split(":").map(Number);
    return h * 60 + m > minutesNow;
  });
}

export default function BookingForm({ onBooked }) {
  const [therapists, setTherapists] = useState([]);
  const [form, setForm] = useState({ therapistId: "", date: "", time: "", duration: "50" });
  const [message, setMessage] = useState({ text: "", kind: "" });
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    getTherapists().then(setTherapists).catch(() => setTherapists([]));
  }, []);

  const set = (field) => (e) => setForm({ ...form, [field]: e.target.value });
  const times = slotsFor(form.date);

  async function handleSubmit(e) {
    e.preventDefault();
    setBusy(true);
    setMessage({ text: "", kind: "" });
    try {
      await bookAppointment(Number(form.therapistId), `${form.date}T${form.time}`, Number(form.duration));
      setMessage({ text: "Session booked.", kind: "success" });
      setForm({ ...form, date: "", time: "" });
      onBooked();
    } catch (err) {
      setMessage({ text: err.message, kind: "error" });
    } finally {
      setBusy(false);
    }
  }

  return (
    <form className="card stack booking" onSubmit={handleSubmit}>
      <h2>Book a session</h2>
      {therapists.length === 0 ? (
        <p className="muted">No therapists are available to book yet.</p>
      ) : (
        <>
          <div className="booking-grid">
            <div className="field booking-therapist">
              <label htmlFor="book-ther">Therapist</label>
              <select id="book-ther" value={form.therapistId} onChange={set("therapistId")} required>
                <option value="">Choose a therapist</option>
                {therapists.map((t) => (
                  <option key={t.id} value={t.id}>
                    {t.name}{t.specializations ? ` · ${t.specializations}` : ""}
                  </option>
                ))}
              </select>
            </div>
            <div className="field grow">
              <label htmlFor="book-date">Date</label>
              <input id="book-date" type="date" min={todayString()} value={form.date} onChange={set("date")} required />
            </div>
            <div className="field grow">
              <label htmlFor="book-time">Time</label>
              <select id="book-time" value={times.includes(form.time) ? form.time : ""} onChange={set("time")} required>
                <option value="">{form.date && times.length === 0 ? "No times left today" : "Choose a time"}</option>
                {times.map((t) => (
                  <option key={t} value={t}>{slotLabel(t)}</option>
                ))}
              </select>
            </div>
            <div className="field grow">
              <label htmlFor="book-dur">Length</label>
              <select id="book-dur" value={form.duration} onChange={set("duration")}>
                <option value="30">30 min</option>
                <option value="50">50 min</option>
              </select>
            </div>
          </div>
          <div className="row align-center">
            <button type="submit" className="button primary" disabled={busy}>
              {busy ? "Booking..." : "Book session"}
            </button>
            {message.text && (
              <p className={message.kind === "error" ? "error-text" : "success-text"} role="status">{message.text}</p>
            )}
          </div>
        </>
      )}
    </form>
  );
}
