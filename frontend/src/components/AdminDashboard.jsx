import { useCallback, useEffect, useState } from "react";
import {
  getAdminActivity,
  getAdminCrisisAlerts,
  getAdminNotedPatients,
  getAdminSummary,
  getAdminTherapists,
  readPatientNotesAsAdmin,
  resolveAdminCrisisAlert,
  restoreUser,
  revokeTherapist,
  searchUsers,
  suspendUser,
  verifyTherapist,
} from "../api.js";
import { formatWhen } from "../format.js";

const ROLE_LABELS = { Client: "Patient", Anonymous: "Anonymous", Therapist: "Therapist", Admin: "Admin" };

const ACTION_LABELS = {
  VerifyTherapist: "Verified therapist",
  RevokeVerification: "Removed verification",
  SuspendUser: "Suspended account",
  RestoreUser: "Restored account",
  ResolveCrisisAlert: "Closed crisis alert",
  ViewClinicalNotes: "Read clinical notes",
};

// "2026-11-30" -> "Nov 30"
function formatDay(isoDate) {
  const [y, m, d] = isoDate.split("-").map(Number);
  return new Date(y, m - 1, d).toLocaleDateString("en-US", { month: "short", day: "numeric" });
}

// Admin home: crisis alerts, the report, therapist verification, accounts, clinical notes and the activity log.
// Admins never see journals, messages or chats. They can read clinical notes, and every time they
// do it is written to the activity log.
export default function AdminDashboard({ user }) {
  const [summary, setSummary] = useState(null);
  const [therapists, setTherapists] = useState([]);
  const [activity, setActivity] = useState([]);
  const [query, setQuery] = useState("");
  const [accounts, setAccounts] = useState([]);
  const [error, setError] = useState("");
  const [busyId, setBusyId] = useState(null);
  const [alerts, setAlerts] = useState([]);
  const [noted, setNoted] = useState([]);
  const [openNotes, setOpenNotes] = useState(null); // the notes an admin chose to read

  const loadAccounts = useCallback((q) => {
    searchUsers(q).then(setAccounts).catch((err) => setError(err.message));
  }, []);

  const load = useCallback(() => {
    Promise.all([getAdminSummary(), getAdminTherapists(), getAdminActivity(), getAdminCrisisAlerts(), getAdminNotedPatients()])
      .then(([s, t, a, c, n]) => {
        setSummary(s);
        setTherapists(t);
        setActivity(a);
        setAlerts(c);
        setNoted(n);
        setError("");
      })
      .catch((err) => setError(err.message));
  }, []);

  useEffect(() => {
    load();
    loadAccounts("");
    const timer = setInterval(load, 30000); // new crisis alerts show up without reloading
    return () => clearInterval(timer);
  }, [load, loadAccounts]);

  // Search as you type (after a short pause)
  useEffect(() => {
    const timer = setTimeout(() => loadAccounts(query), 300);
    return () => clearTimeout(timer);
  }, [query, loadAccounts]);

  async function run(id, action) {
    setBusyId(id);
    setError("");
    try {
      await action();
      load();
      loadAccounts(query);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusyId(null);
    }
  }

  const handleVerify = (t) => run(`t${t.id}`, () => verifyTherapist(t.id));

  function handleRevoke(t) {
    const reason = window.prompt(`Remove verification from ${t.name}? Patients won't be able to book them.\n\nReason (optional):`);
    if (reason === null) return;
    run(`t${t.id}`, () => revokeTherapist(t.id, reason));
  }

  function handleSuspend(a) {
    const reason = window.prompt(
      `Suspend ${a.name} (${a.username})? They'll be signed out and can't sign in until restored.\n\nReason (optional):`,
    );
    if (reason === null) return;
    run(`u${a.id}`, () => suspendUser(a.id, reason));
  }

  const handleRestore = (a) => run(`u${a.id}`, () => restoreUser(a.id));

  function handleResolveAlert(a) {
    const note = window.prompt(
      `Close the crisis alert for ${a.clientName}? Only do this once someone has checked in with them.\n\nWhat was done (saved in the activity log):`,
    );
    if (note === null) return;
    run(`c${a.clientId}`, () => resolveAdminCrisisAlert(a.clientId, note));
  }

  async function handleReadNotes(p) {
    const reason = window.prompt(
      `Read the clinical notes for ${p.clientName}? This is recorded in the activity log.\n\nReason:`,
    );
    if (reason === null) return;
    setBusyId(`n${p.clientId}`);
    setError("");
    try {
      setOpenNotes(await readPatientNotesAsAdmin(p.clientId, reason));
      load();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusyId(null);
    }
  }

  const waiting = therapists.filter((t) => !t.verified);
  const maxWeek = Math.max(1, ...(summary?.newAccountsByWeek ?? []).map((w) => w.count));

  return (
    <main className="container page stack-lg admin-page">
      <div className="row-between">
        <div>
          <h1>Admin dashboard</h1>
          <p className="muted lead">
            Signed in as {user.displayName}. You never see journals, messages or AI chats. Reading clinical notes is logged.
          </p>
        </div>
        <button type="button" className="button outline no-print" onClick={() => window.print()} disabled={!summary}>
          Print report
        </button>
      </div>

      {error && <p className="error-text" role="alert">{error}</p>}

      {/* ---------- Crisis alerts ---------- */}
      <section className="card stack" aria-labelledby="admin-alerts-title" aria-live="polite">
        <h2 id="admin-alerts-title">
          Crisis alerts
          {alerts.length > 0 && <span className="badge badge-crisis">{alerts.length} open</span>}
        </h2>
        <p className="muted">
          From the "Need help now" button, or a journal entry our crisis check flagged (the entry itself stays private).
          Their therapist sees these too. Patients with no therapist rely on you.
        </p>
        {alerts.length === 0 ? (
          <p className="muted">No open crisis alerts.</p>
        ) : (
          <ul className="alert-list">
            {alerts.map((a) => (
              <li key={a.clientId}>
                <span>
                  <strong>{a.clientName}</strong> ({a.username}) ·{" "}
                  {a.source === "Journal" ? "journal entry flagged" : "pressed \"Need help now\""}
                  {a.raisedAt ? ` · ${formatWhen(a.raisedAt)}` : ""}
                  <br />
                  {a.therapistNames.length > 0
                    ? `Therapist: ${a.therapistNames.join(", ")}`
                    : "No therapist yet. Someone from the team needs to follow up."}
                </span>
                <button type="button" className="button outline small" disabled={busyId === `c${a.clientId}`}
                  onClick={() => handleResolveAlert(a)} aria-label={`Mark the alert for ${a.clientName} as followed up`}>
                  Mark as followed up
                </button>
              </li>
            ))}
          </ul>
        )}
      </section>

      {/* ---------- Report ---------- */}
      <section className="card stack" aria-labelledby="report-title">
        <div className="row-between">
          <h2 id="report-title">Report</h2>
          {summary && <span className="muted">Generated {formatWhen(summary.generatedAt)}</span>}
        </div>
        {!summary ? (
          <p className="muted">Loading the report...</p>
        ) : (
          <>
            <h3 className="report-heading">Accounts</h3>
            <div className="stat-grid">
              <Stat label="Patients" value={summary.patients} />
              <Stat label="Anonymous users" value={summary.anonymousUsers} />
              <Stat label="Therapists" value={summary.therapists}
                note={summary.therapistsWaiting ? `${summary.therapistsWaiting} waiting for verification` : "All verified"}
                highlight={summary.therapistsWaiting > 0} />
              <Stat label="Suspended accounts" value={summary.suspendedAccounts} />
            </div>

            <h3 className="report-heading">Sessions</h3>
            <div className="stat-grid">
              <Stat label="Upcoming" value={summary.upcomingSessions} note={`${summary.sessionsNext7Days} in the next 7 days`} />
              <Stat label="Completed" value={summary.completedSessions} />
              <Stat label="Cancelled" value={summary.cancelledSessions} />
              <Stat label="Voice calls (7 days)" value={summary.callsLast7Days} />
            </div>

            <h3 className="report-heading">Wellbeing and safety (last 7 days)</h3>
            <div className="stat-grid">
              <Stat label="Open crisis alerts" value={summary.openCrisisAlerts}
                note={`Waiting for a follow-up · ${summary.journalCrisisFlagsLast7Days} journal entries flagged`}
                highlight={summary.openCrisisAlerts > 0} />
              <Stat label="Mood check-ins and journal entries" value={summary.moodCheckInsLast7Days} />
              <Stat label="Therapist messages" value={summary.followUpMessagesLast7Days} />
              <Stat label="AI assistant chats" value={summary.aiChatsLast7Days}
                note={`${summary.aiMessagesLast7Days} messages · ${summary.aiCrisisFlagsLast7Days} crisis checks triggered`} />
            </div>

            <h3 className="report-heading">New accounts per week</h3>
            <table className="data-table week-table">
              <caption className="sr-only">New accounts per week, last 8 weeks</caption>
              <thead>
                <tr><th scope="col">Week of</th><th scope="col">New accounts</th><th scope="col" aria-hidden="true"></th></tr>
              </thead>
              <tbody>
                {summary.newAccountsByWeek.map((w) => (
                  <tr key={w.weekStart}>
                    <td>{formatDay(w.weekStart)}</td>
                    <td className="num">{w.count}</td>
                    <td className="bar-cell" aria-hidden="true">
                      <span className="bar" style={{ width: `${(w.count / maxWeek) * 100}%` }} />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </>
        )}
      </section>

      {/* ---------- Therapists ---------- */}
      <section className="card stack no-print" aria-labelledby="therapists-title">
        <h2 id="therapists-title">
          Therapists
          {waiting.length > 0 && <span className="badge">{waiting.length} waiting</span>}
        </h2>
        <p className="muted">Patients can only book verified therapists. Check their credentials before approving.</p>
        {therapists.length === 0 ? (
          <p className="muted">No therapist accounts yet.</p>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th scope="col">Therapist</th>
                  <th scope="col">Specializations</th>
                  <th scope="col">Joined</th>
                  <th scope="col">Status</th>
                  <th scope="col"><span className="sr-only">Actions</span></th>
                </tr>
              </thead>
              <tbody>
                {therapists.map((t) => (
                  <tr key={t.id}>
                    <td><strong>{t.name}</strong><br /><span className="muted">{t.username}</span></td>
                    <td>{t.specializations || <span className="muted">Not given</span>}</td>
                    <td>{t.joinedAt ? formatWhen(t.joinedAt) : ""}</td>
                    <td>
                      {!t.active ? (
                        <span className="pill pill-cancelled">Suspended</span>
                      ) : t.verified ? (
                        <span className="pill pill-scheduled" title={t.verifiedBy ? `By ${t.verifiedBy}` : undefined}>Verified</span>
                      ) : (
                        <span className="pill pill-waiting">Waiting</span>
                      )}
                    </td>
                    <td className="actions">
                      {t.verified ? (
                        <button type="button" className="button ghost small" disabled={busyId === `t${t.id}`}
                          onClick={() => handleRevoke(t)} aria-label={`Remove verification from ${t.name}`}>
                          Remove verification
                        </button>
                      ) : (
                        <button type="button" className="button primary small" disabled={busyId === `t${t.id}` || !t.active}
                          onClick={() => handleVerify(t)} aria-label={`Verify ${t.name}`}>
                          Verify
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {/* ---------- Accounts ---------- */}
      <section className="card stack no-print" aria-labelledby="accounts-title">
        <h2 id="accounts-title">Accounts</h2>
        <div className="field">
          <label htmlFor="admin-search">Search by username or name</label>
          <input id="admin-search" type="search" value={query} maxLength={50}
            placeholder="e.g. jordan" onChange={(e) => setQuery(e.target.value)} />
        </div>
        {accounts.length === 0 ? (
          <p className="muted">No accounts match.</p>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th scope="col">Name</th>
                  <th scope="col">Role</th>
                  <th scope="col">Joined</th>
                  <th scope="col">Status</th>
                  <th scope="col"><span className="sr-only">Actions</span></th>
                </tr>
              </thead>
              <tbody>
                {accounts.map((a) => (
                  <tr key={a.id}>
                    <td><strong>{a.name}</strong><br /><span className="muted">{a.username}</span></td>
                    <td>{ROLE_LABELS[a.role] ?? a.role}</td>
                    <td>{a.joinedAt ? formatWhen(a.joinedAt) : ""}</td>
                    <td>
                      {a.active ? <span className="pill pill-scheduled">Active</span>
                        : <span className="pill pill-cancelled">Suspended</span>}
                    </td>
                    <td className="actions">
                      {a.role === "Admin" ? null : a.active ? (
                        <button type="button" className="button ghost small" disabled={busyId === `u${a.id}`}
                          onClick={() => handleSuspend(a)} aria-label={`Suspend ${a.name}`}>
                          Suspend
                        </button>
                      ) : (
                        <button type="button" className="button outline small" disabled={busyId === `u${a.id}`}
                          onClick={() => handleRestore(a)} aria-label={`Restore ${a.name}`}>
                          Restore
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {/* ---------- Clinical notes ---------- */}
      <section className="card stack no-print" aria-labelledby="admin-notes-title">
        <h2 id="admin-notes-title">Clinical notes</h2>
        <p className="muted">Therapists' session notes. Opening a patient's notes asks for a reason and is recorded in the activity log.</p>
        {noted.length === 0 ? (
          <p className="muted">No clinical notes yet.</p>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th scope="col">Patient</th>
                  <th scope="col">Notes</th>
                  <th scope="col">Last note</th>
                  <th scope="col"><span className="sr-only">Actions</span></th>
                </tr>
              </thead>
              <tbody>
                {noted.map((p) => (
                  <tr key={p.clientId}>
                    <td><strong>{p.clientName}</strong><br /><span className="muted">{p.username}</span></td>
                    <td className="num">{p.noteCount}</td>
                    <td>{p.lastNoteAt ? formatWhen(p.lastNoteAt) : ""}</td>
                    <td className="actions">
                      <button type="button" className="button outline small" disabled={busyId === `n${p.clientId}`}
                        onClick={() => handleReadNotes(p)} aria-label={`Read clinical notes for ${p.clientName}`}>
                        Read notes
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {openNotes && (
          <div className="notes-panel stack">
            <div className="row-between">
              <h3 className="small-heading">Notes for {openNotes.clientName}</h3>
              <button type="button" className="button ghost small" onClick={() => setOpenNotes(null)}>Close</button>
            </div>
            <ul className="journal-list">
              {openNotes.notes.map((n) => (
                <li key={n.id}>
                  <div className="journal-meta">
                    <strong>{formatWhen(n.sessionTime)}</strong>
                    <span className="muted">{n.authorName}{n.updatedAt ? ` · edited ${formatWhen(n.updatedAt)}` : ""}</span>
                  </div>
                  <p className="journal-body">{n.content}</p>
                </li>
              ))}
            </ul>
          </div>
        )}
      </section>

      {/* ---------- Activity log ---------- */}
      <section className="card stack" aria-labelledby="activity-title">
        <h2 id="activity-title">Activity log</h2>
        <p className="muted">Every admin change, and every time an admin reads clinical notes, is recorded here and can't be edited.</p>
        {activity.length === 0 ? (
          <p className="muted">No admin actions yet.</p>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr><th scope="col">When</th><th scope="col">Admin</th><th scope="col">Action</th><th scope="col">Details</th></tr>
              </thead>
              <tbody>
                {activity.map((l) => (
                  <tr key={l.id}>
                    <td className="nowrap">{formatWhen(l.at)}</td>
                    <td>{l.admin}</td>
                    <td>{ACTION_LABELS[l.action] ?? l.action}</td>
                    <td>{l.details}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </main>
  );
}

function Stat({ label, value, note, highlight = false }) {
  return (
    <div className={`stat${highlight ? " stat-highlight" : ""}`}>
      <span className="stat-value">{value}</span>
      <span className="stat-label">{label}</span>
      {note && <span className="stat-note">{note}</span>}
    </div>
  );
}
