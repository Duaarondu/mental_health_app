import { useEffect, useState } from "react";
import { formatWhen, parseLocal } from "../format.js";

// Same rule as the server (CallService): join from 10 minutes before until 30 minutes after the end
const JOIN_EARLY_MIN = 10;
const JOIN_LATE_MIN = 30;

// The current time, updated every 30 seconds (so "Join call" buttons appear on their own)
export function useNow() {
  const [now, setNow] = useState(() => new Date());
  useEffect(() => {
    const timer = setInterval(() => setNow(new Date()), 30000);
    return () => clearInterval(timer);
  }, []);
  return now;
}

export function canJoinCall(appt, now = new Date()) {
  if (appt.status !== "Scheduled") return false;
  const start = parseLocal(appt.scheduledTime).getTime();
  const end = start + appt.duration * 60000;
  const t = now.getTime();
  return t >= start - JOIN_EARLY_MIN * 60000 && t <= end + JOIN_LATE_MIN * 60000;
}

// Used by patients (shows the therapist) and therapists (shows the client)
// onNotes (therapists): opens the clinical notes for that session
export default function AppointmentList({ title, appointments, viewer, onCancel, onJoinCall, onNotes, activeCallId, emptyText }) {
  const now = useNow();

  return (
    <section className="card stack">
      <h2>{title}</h2>
      {appointments.length === 0 ? (
        <p className="muted">{emptyText}</p>
      ) : (
        <ul className="appt-list">
          {appointments.map((a) => {
            const other = viewer === "therapist" ? a.clientName : a.therapistName;
            const joinable = onJoinCall && canJoinCall(a, now);
            return (
              <li key={a.id}>
                <div className="appt-main">
                  <strong>{formatWhen(a.scheduledTime)}</strong>
                  <span className="muted">
                    {other} · {a.duration} min
                  </span>
                </div>
                <span className={`pill pill-${a.status.toLowerCase()}`}>{a.status}</span>
                {joinable && (
                  <button type="button" className="button primary small" disabled={activeCallId === a.id}
                    onClick={() => onJoinCall(a)} aria-label={`Join call with ${other}`}>
                    {activeCallId === a.id ? "In call" : "Join call"}
                  </button>
                )}
                {onNotes && a.status !== "Cancelled" && (
                  <button type="button" className="button outline small" onClick={() => onNotes(a)}
                    aria-label={`Notes for the session with ${other} on ${formatWhen(a.scheduledTime)}`}>
                    Notes
                  </button>
                )}
                {a.status === "Scheduled" && onCancel && (
                  <button type="button" className="button ghost small" onClick={() => onCancel(a)}>
                    Cancel
                  </button>
                )}
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}
