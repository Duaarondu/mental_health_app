import { useCallback, useEffect, useRef, useState } from "react";
import { getMessageThreads } from "../api.js";
import { formatWhen } from "../format.js";
import MessageThread from "./MessageThread.jsx";

// "Messages from your therapist": only shown once a therapist has written.
export default function PatientMessages({ onCrisis }) {
  const [threads, setThreads] = useState([]);
  const [open, setOpen] = useState(null);
  const [chosen, setChosen] = useState(false); // the patient opened a conversation themselves
  const autoOpened = useRef(false);

  const load = useCallback(() => {
    getMessageThreads().then(setThreads).catch(() => {});
  }, []);

  useEffect(() => {
    load();
    const timer = setInterval(load, 30000);
    return () => clearInterval(timer);
  }, [load]);

  // Open the newest unread follow-up automatically, once per visit
  useEffect(() => {
    if (autoOpened.current) return;
    const unread = threads.find((t) => t.unread > 0);
    if (unread) {
      autoOpened.current = true;
      setOpen(unread.otherUserId);
    }
  }, [threads]);

  function choose(id) {
    autoOpened.current = true;
    setChosen(true);
    setOpen(id);
  }

  if (threads.length === 0) return null;
  const unreadTotal = threads.reduce((n, t) => n + t.unread, 0);
  const current = threads.find((t) => t.otherUserId === open);

  return (
    <section className="card stack messages-card" aria-labelledby="messages-title">
      <h2 id="messages-title">
        Messages from your therapist
        {unreadTotal > 0 && <span className="badge">{unreadTotal} new</span>}
      </h2>

      {threads.length > 1 && (
        <ul className="thread-list">
          {threads.map((t) => (
            <li key={t.otherUserId}>
              <button type="button" className={`thread-row${t.otherUserId === open ? " active" : ""}`}
                onClick={() => choose(t.otherUserId)}>
                <strong>{t.otherName}</strong>
                {t.unread > 0 && <span className="badge">{t.unread}</span>}
                <span className="muted">{formatWhen(t.lastAt)}</span>
              </button>
            </li>
          ))}
        </ul>
      )}

      {current ? (
        <MessageThread key={current.otherUserId} otherUserId={current.otherUserId} otherName={current.otherName}
          viewer="patient" autoFocus={chosen} onChanged={load} onCrisis={onCrisis}
          onClose={threads.length > 1 ? () => setOpen(null) : undefined} />
      ) : threads.length === 1 ? (
        <button type="button" className="thread-row" onClick={() => choose(threads[0].otherUserId)}>
          <strong>{threads[0].otherName}</strong>
          <span className="thread-preview">{threads[0].lastFromMe ? "You: " : ""}{threads[0].lastMessage}</span>
          <span className="muted">{formatWhen(threads[0].lastAt)}</span>
        </button>
      ) : null}
    </section>
  );
}
