import { useCallback, useEffect, useState } from "react";
import { getMyPatients, getPatientNotes, saveSessionNote } from "../api.js";
import { formatWhen } from "../format.js";
import { LockIcon } from "./Icons.jsx";

const MAX_LENGTH = 10000;

// Clinical notes for the therapist. One note per session, written by that session's therapist.
// Everyone on the patient's care team (any therapist with a session with them) can read them;
// admins can too, and each admin view is logged. Patients never see these.
// focus = { clientId, appointmentId } when "Notes" is pressed on a session in the schedule.
export default function PatientNotes({ focus, refreshKey }) {
  const [patients, setPatients] = useState([]);
  const [openId, setOpenId] = useState(null);
  const [detail, setDetail] = useState(null);
  const [sessionId, setSessionId] = useState("");
  const [text, setText] = useState("");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [saved, setSaved] = useState("");

  const loadPatients = useCallback(() => {
    getMyPatients().then(setPatients).catch((err) => setError(err.message));
  }, []);

  useEffect(loadPatients, [loadPatients, refreshKey]);

  // Pick a session and put its note (if any) in the editor
  const choose = useCallback((d, appointmentId) => {
    const id = appointmentId ?? d.mySessions.find((s) => !s.hasNote)?.appointmentId ?? d.mySessions[0]?.appointmentId;
    setSessionId(id ? String(id) : "");
    const existing = d.notes.find((n) => n.mine && n.appointmentId === id);
    setText(existing ? existing.content : "");
  }, []);

  const openPatient = useCallback((clientId, appointmentId) => {
    setOpenId(clientId);
    setDetail(null);
    setError("");
    setSaved("");
    getPatientNotes(clientId)
      .then((d) => {
        setDetail(d);
        choose(d, appointmentId);
      })
      .catch((err) => setError(err.message));
  }, [choose]);

  // "Notes" on a session in the schedule opens that patient and session
  useEffect(() => {
    if (focus) openPatient(focus.clientId, focus.appointmentId);
  }, [focus, openPatient]);

  function changeSession(value) {
    setSaved("");
    choose(detail, Number(value));
  }

  async function handleSave(e) {
    e.preventDefault();
    if (!text.trim()) {
      setError("Write the note first.");
      return;
    }
    setSaving(true);
    setError("");
    try {
      await saveSessionNote(Number(sessionId), text);
      const d = await getPatientNotes(openId);
      setDetail(d);
      setSaved("Note saved.");
      loadPatients();
    } catch (err) {
      setError(err.message);
    } finally {
      setSaving(false);
    }
  }

  const current = detail?.notes.find((n) => n.mine && String(n.appointmentId) === sessionId);

  return (
    <section className="card stack" aria-labelledby="notes-title" id="patient-notes">
      <div className="journal-head">
        <h2 id="notes-title">Clinical notes</h2>
        <p className="private-note">
          <LockIcon /> Shared with the patient's care team and admins (admin views are logged). Patients can't see them.
        </p>
      </div>

      {patients.length === 0 ? (
        <p className="muted">When a patient books with you, you can keep notes on their sessions here.</p>
      ) : (
        <ul className="thread-list">
          {patients.map((p) => (
            <li key={p.clientId}>
              <button type="button" className={`thread-row${openId === p.clientId ? " active" : ""}`}
                aria-expanded={openId === p.clientId} onClick={() => openPatient(p.clientId)}>
                <strong>{p.clientName}</strong>
                {p.crisisOpen && <span className="pill pill-crisis">Crisis alert</span>}
                <span className="thread-preview">
                  {p.noteCount === 0 ? "No notes yet" : `${p.noteCount} note${p.noteCount === 1 ? "" : "s"}`}
                </span>
                <span className="muted">
                  {p.nextSession ? `Next: ${formatWhen(p.nextSession)}` : p.lastSession ? `Last: ${formatWhen(p.lastSession)}` : ""}
                </span>
              </button>
            </li>
          ))}
        </ul>
      )}

      {error && <p className="error-text" role="alert">{error}</p>}

      {openId && !detail && !error && <p className="muted">Loading notes...</p>}

      {detail && (
        <div className="notes-panel stack">
          <h3 className="small-heading">{detail.clientName}</h3>

          {detail.mySessions.length > 0 && (
            <form className="stack" onSubmit={handleSave}>
              <div className="field">
                <label htmlFor="note-session">Session</label>
                <select id="note-session" value={sessionId} onChange={(e) => changeSession(e.target.value)}>
                  {detail.mySessions.map((s) => (
                    <option key={s.appointmentId} value={s.appointmentId}>
                      {formatWhen(s.scheduledTime)} · {s.duration} min{s.hasNote ? " · has note" : ""}
                    </option>
                  ))}
                </select>
              </div>
              <div className="field">
                <label htmlFor="note-text">{current ? "Edit your note" : "Your note"}</label>
                <textarea id="note-text" className="journal-text" value={text} maxLength={MAX_LENGTH}
                  onChange={(e) => { setText(e.target.value); setSaved(""); }}
                  placeholder="What you worked on, how they're doing, risk, and the plan for next time." />
                <small className="muted">{text.length} / {MAX_LENGTH}</small>
              </div>
              <div className="row-sm">
                <button type="submit" className="button primary" disabled={saving || !sessionId}>
                  {saving ? "Saving..." : current ? "Update note" : "Save note"}
                </button>
                {saved && <span className="saved-text" role="status">{saved}</span>}
              </div>
            </form>
          )}

          <h3 className="small-heading">Care team notes</h3>
          {detail.notes.length === 0 ? (
            <p className="muted">No notes yet.</p>
          ) : (
            <ul className="journal-list">
              {detail.notes.map((n) => (
                <li key={n.id}>
                  <div className="journal-meta">
                    <strong>{formatWhen(n.sessionTime)}</strong>
                    <span className="muted">
                      {n.mine ? "You" : n.authorName}
                      {n.updatedAt ? ` · edited ${formatWhen(n.updatedAt)}` : ""}
                    </span>
                  </div>
                  <p className="journal-body">{n.content}</p>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </section>
  );
}
