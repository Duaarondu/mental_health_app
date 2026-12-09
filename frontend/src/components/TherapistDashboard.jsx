import { useCallback, useEffect, useState } from "react";
import { cancelAppointment, getAppointments, getCrisisAlerts, getMessageThreads, resolveCrisisAlert } from "../api.js";
import { formatWhen, greeting } from "../format.js";
import AppointmentList, { canJoinCall, useNow } from "./AppointmentList.jsx";
import CallPanel from "./CallPanel.jsx";
import HoursEditor from "./HoursEditor.jsx";
import MessageThread from "./MessageThread.jsx";
import PatientNotes from "./PatientNotes.jsx";

// Starting text for a follow-up after a crisis alert; the therapist can edit it before sending.
const FOLLOW_UP_TEMPLATE =
  "Hi, I saw that you reached out through MindCare. How are you doing right now? " +
  "If you're in danger, please call or text 988 or call 911. I'm here, and we can talk more at our next session.";

export default function TherapistDashboard({ user }) {
  const [appointments, setAppointments] = useState([]);
  const [alerts, setAlerts] = useState([]);
  const [threads, setThreads] = useState([]);
  const [open, setOpen] = useState(null); // { id, name, draft }
  const [error, setError] = useState("");
  const [call, setCall] = useState(null); // the appointment whose call is open
  const [notesFocus, setNotesFocus] = useState(null); // { clientId, appointmentId } from "Notes"
  const clock = useNow();

  const load = useCallback(() => {
    // Messages load separately so a problem there never hides crisis alerts or the schedule
    getMessageThreads().then(setThreads).catch(() => {});
    Promise.all([getAppointments(), getCrisisAlerts()])
      .then(([appts, crisis]) => {
        setAppointments(appts);
        setAlerts(crisis);
        setError("");
      })
      .catch((err) => setError(err.message));
  }, []);

  useEffect(() => {
    load();
    const timer = setInterval(load, 30000); // check for new crisis alerts and replies every 30 seconds
    return () => clearInterval(timer);
  }, [load]);

  const refreshThreads = useCallback(() => {
    getMessageThreads().then(setThreads).catch(() => {});
  }, []);

  function openFollowUp(alert) {
    const existing = threads.some((t) => t.otherUserId === alert.clientId);
    setOpen({ id: alert.clientId, name: alert.clientName, draft: existing ? "" : FOLLOW_UP_TEMPLATE });
  }

  async function handleResolve(clientId) {
    try {
      await resolveCrisisAlert(clientId);
      load();
    } catch (err) {
      setError(err.message);
    }
  }

  function openNotes(appt) {
    setNotesFocus({ clientId: appt.clientId, appointmentId: appt.id });
    document.getElementById("patient-notes")?.scrollIntoView({ behavior: "smooth", block: "start" });
  }

  async function handleCancel(appt) {
    if (!window.confirm(`Cancel the session with ${appt.clientName} on ${formatWhen(appt.scheduledTime)}?`)) return;
    try {
      await cancelAppointment(appt.id);
      load();
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <main className="container page stack-lg">
      <div>
        <h1>{greeting()}, {user.displayName}</h1>
        <p className="muted lead">Here's your schedule and anyone who needs you.</p>
      </div>

      {!user.verified && (
        <p className="info-banner">
          Your account is waiting for verification. Patients can't book you until it's approved.
        </p>
      )}
      {error && <p className="error-text" role="alert">{error}</p>}

      {appointments.filter((a) => canJoinCall(a, clock) && call?.id !== a.id).map((a) => (
        <div key={a.id} className="call-ready" role="status">
          <span>
            Your session with <strong>{a.clientName}</strong> is ready ({formatWhen(a.scheduledTime)}).
          </span>
          <button type="button" className="button primary small" onClick={() => setCall(a)}>
            Join call
          </button>
        </div>
      ))}
      {call && (
        <CallPanel key={call.id} appointment={call} otherName={call.clientName} onClose={() => setCall(null)} />
      )}

      <section className="card stack" aria-live="polite">
        <h2>Crisis alerts</h2>
        {alerts.length === 0 ? (
          <p className="muted">No one needs urgent follow-up right now.</p>
        ) : (
          <ul className="alert-list">
            {alerts.map((a) => (
              <li key={a.clientId}>
                <span>
                  {a.source === "Journal" ? (
                    <>
                      <strong>{a.clientName}</strong> wrote a journal entry that our crisis check flagged
                      {a.raisedAt ? ` (${formatWhen(a.raisedAt)})` : ""}. The entry stays private, so please check in with them.
                    </>
                  ) : (
                    <>
                      <strong>{a.clientName}</strong> pressed "Need help now" and asked you to follow up
                      {a.raisedAt ? ` (${formatWhen(a.raisedAt)})` : ""}.
                    </>
                  )}
                </span>
                <span className="row-sm">
                  <button type="button" className="button primary small" onClick={() => openFollowUp(a)}>
                    Send follow-up
                  </button>
                  <button type="button" className="button outline small" onClick={() => handleResolve(a.clientId)}>
                    Mark as followed up
                  </button>
                </span>
              </li>
            ))}
          </ul>
        )}
      </section>

      <section className="card stack" aria-labelledby="followups-title">
        <h2 id="followups-title">
          Follow-up messages
          {threads.some((t) => t.unread > 0) && (
            <span className="badge">{threads.reduce((n, t) => n + t.unread, 0)} new</span>
          )}
        </h2>
        {open && (
          <MessageThread key={open.id} otherUserId={open.id} otherName={open.name} viewer="therapist"
            draft={open.draft} autoFocus onChanged={refreshThreads} onClose={() => setOpen(null)} />
        )}
        {threads.length === 0 && !open ? (
          <p className="muted">When you send a follow-up to a client, the conversation shows up here.</p>
        ) : (
          <ul className="thread-list">
            {threads.map((t) => (
              <li key={t.otherUserId}>
                <button type="button" className={`thread-row${open?.id === t.otherUserId ? " active" : ""}`}
                  onClick={() => setOpen({ id: t.otherUserId, name: t.otherName, draft: "" })}>
                  <strong>{t.otherName}</strong>
                  {t.unread > 0 && <span className="badge">{t.unread}</span>}
                  <span className="thread-preview">{t.lastFromMe ? "You: " : ""}{t.lastMessage}</span>
                  <span className="muted">{formatWhen(t.lastAt)}</span>
                </button>
              </li>
            ))}
          </ul>
        )}
      </section>

      <AppointmentList
        title="Your schedule"
        appointments={appointments}
        viewer="therapist"
        onCancel={handleCancel}
        onJoinCall={setCall}
        onNotes={openNotes}
        activeCallId={call?.id}
        emptyText="No sessions booked with you yet."
      />

      <PatientNotes focus={notesFocus} refreshKey={appointments.length} />

      <HoursEditor />
    </main>
  );
}
