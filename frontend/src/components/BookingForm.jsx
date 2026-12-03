import { useEffect, useState } from "react";
import { bookAppointment, getOpenTimes, getTherapists } from "../api.js";
import { timeLabel, zoneLabel } from "./HoursEditor.jsx";

<<<<<<< ours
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

=======
// "2026-12-03" -> "Thu, Dec 3"
function dayLabel(isoDate) {
  const [y, m, d] = isoDate.split("-").map(Number);
  return new Date(y, m - 1, d).toLocaleDateString("en-US", { weekday: "short", month: "short", day: "numeric" });
}

// Patients pick a therapist and length, then one of the therapist's open times
// (inside their available hours and not already booked) for the next two weeks.
>>>>>>> theirs
export default function BookingForm({ onBooked }) {
  const [therapists, setTherapists] = useState([]);
  const [form, setForm] = useState({ therapistId: "", duration: "50", date: "", time: "" });
  const [open, setOpen] = useState(null); // { timeZone, days: [{ date, times }] }
  const [loadingTimes, setLoadingTimes] = useState(false);
  const [message, setMessage] = useState({ text: "", kind: "" });
  const [busy, setBusy] = useState(false);
  const [refresh, setRefresh] = useState(0);

  useEffect(() => {
    getTherapists().then(setTherapists).catch(() => setTherapists([]));
  }, []);

<<<<<<< ours
  const set = (field) => (e) => setForm({ ...form, [field]: e.target.value });
  const times = slotsFor(form.date);
=======
  // Load the open times whenever the therapist or length changes
  useEffect(() => {
    if (!form.therapistId) {
      setOpen(null);
      return undefined;
    }
    let cancelled = false;
    setLoadingTimes(true);
    getOpenTimes(form.therapistId, form.duration)
      .then((o) => {
        if (cancelled) return;
        setOpen(o);
        setForm((f) => {
          const day = o.days.find((d) => d.date === f.date);
          return {
            ...f,
            date: day ? f.date : o.days[0]?.date ?? "",
            time: day && day.times.includes(f.time) ? f.time : "",
          };
        });
      })
      .catch((err) => !cancelled && setMessage({ text: err.message, kind: "error" }))
      .finally(() => !cancelled && setLoadingTimes(false));
    return () => {
      cancelled = true;
    };
  }, [form.therapistId, form.duration, refresh]);

  const set = (field) => (e) => {
    setMessage({ text: "", kind: "" });
    setForm({ ...form, [field]: e.target.value, ...(field === "date" ? { time: "" } : {}) });
  };

  const times = open?.days.find((d) => d.date === form.date)?.times ?? [];
>>>>>>> theirs

  async function handleSubmit(e) {
    e.preventDefault();
    setBusy(true);
    setMessage({ text: "", kind: "" });
    try {
      await bookAppointment(Number(form.therapistId), `${form.date}T${form.time}`, Number(form.duration));
      setMessage({ text: "Session booked.", kind: "success" });
      setForm({ ...form, time: "" });
      setRefresh((n) => n + 1); // that time is no longer open
      onBooked();
    } catch (err) {
      setMessage({ text: err.message, kind: "error" });
      setRefresh((n) => n + 1);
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
<<<<<<< ours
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
=======
>>>>>>> theirs
              <label htmlFor="book-dur">Length</label>
              <select id="book-dur" value={form.duration} onChange={set("duration")}>
                <option value="30">30 min</option>
                <option value="50">50 min</option>
              </select>
            </div>
            <div className="field grow">
              <label htmlFor="book-date">Day</label>
              <select id="book-date" value={form.date} onChange={set("date")} required
                disabled={!open || open.days.length === 0}>
                {!form.therapistId && <option value="">Choose a therapist first</option>}
                {open && open.days.length === 0 && <option value="">No open times</option>}
                {open?.days.map((d) => (
                  <option key={d.date} value={d.date}>
                    {dayLabel(d.date)} ({d.times.length} open)
                  </option>
                ))}
              </select>
            </div>
            <div className="field grow">
              <label htmlFor="book-time">Time</label>
              <select id="book-time" value={form.time} onChange={set("time")} required disabled={times.length === 0}>
                <option value="">{loadingTimes ? "Loading..." : "Choose a time"}</option>
                {times.map((t) => (
                  <option key={t} value={t}>{timeLabel(t)}</option>
                ))}
              </select>
            </div>
          </div>
          {open && (
            <p className="muted small-text">
              {open.days.length === 0
                ? "This therapist has no open times in the next two weeks. Try another therapist."
                : `Showing open times for the next two weeks (${zoneLabel(open.timeZone)}).`}
            </p>
          )}
          <div className="row align-center">
            <button type="submit" className="button primary" disabled={busy || !form.time}>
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
