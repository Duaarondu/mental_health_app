import { useCallback, useEffect, useRef, useState } from "react";
import { getMessageThread, sendMessage } from "../api.js";
import { formatWhen } from "../format.js";

const MAX_LENGTH = 2000;

// One private conversation between a patient and their therapist.
// viewer: "patient" | "therapist". draft: text to start with (e.g. a follow-up template).
export default function MessageThread({
  otherUserId, otherName, viewer, draft = "", autoFocus = false, onClose, onChanged, onCrisis,
}) {
  const [thread, setThread] = useState(null);
  const [text, setText] = useState(draft);
  const [sending, setSending] = useState(false);
  const [error, setError] = useState("");
  const listRef = useRef(null);
  const textRef = useRef(null);

  const load = useCallback(() => {
    getMessageThread(otherUserId)
      .then((t) => {
        setThread(t);
        setError("");
        onChanged?.();
      })
      .catch((err) => setError(err.message));
  }, [otherUserId, onChanged]);

  useEffect(() => {
    load();
    const timer = setInterval(load, 15000); // pick up replies while the conversation is open
    return () => clearInterval(timer);
  }, [load]);

  // Only jump to the reply box when the person opened the conversation themselves
  useEffect(() => {
    if (autoFocus) textRef.current?.focus();
  }, [otherUserId, autoFocus]);

  const count = thread?.messages.length ?? 0;
  useEffect(() => {
    const list = listRef.current;
    if (list) list.scrollTop = list.scrollHeight; // newest at the bottom
  }, [count]);

  async function handleSend(e) {
    e.preventDefault();
    if (!text.trim()) {
      setError("Write a message first.");
      return;
    }
    setSending(true);
    setError("");
    try {
      await sendMessage(otherUserId, text);
      setText("");
      load();
    } catch (err) {
      setError(err.message);
    } finally {
      setSending(false);
    }
  }

  const name = thread?.otherName ?? otherName;
  return (
    <section className="thread" aria-label={`Conversation with ${name}`}>
      <div className="thread-head">
        <h3>{name}</h3>
        {onClose && (
          <button type="button" className="button ghost small" onClick={onClose}>
            Close
          </button>
        )}
      </div>

      {viewer === "patient" && (
        <p className="safety-note">
          Messages aren't watched around the clock. If you're in danger, call or text <a href="tel:988">988</a>, call{" "}
          <a href="tel:911">911</a>, or{" "}
          <button type="button" className="link-button inline" onClick={onCrisis}>see support options</button>.
        </p>
      )}

      {thread && thread.messages.length > 0 && (
        <ol className="message-list" ref={listRef}>
          {thread.messages.map((m) => (
            <li key={m.id} className={m.fromMe ? "from-me" : "from-them"}>
              <p className="bubble">{m.content}</p>
              <span className="muted message-meta">
                {m.fromMe ? "You" : m.senderName} · {formatWhen(m.sentAt)}
              </span>
            </li>
          ))}
        </ol>
      )}
      {thread && thread.messages.length === 0 && (
        <p className="muted">No messages yet. Your follow-up will be the first message they see.</p>
      )}

      {thread && !thread.canReply ? (
        <p className="muted">{thread.replyNote}</p>
      ) : (
        <form className="stack-sm" onSubmit={handleSend}>
          <label htmlFor={`reply-${otherUserId}`} className="sr-only">Message</label>
          <textarea id={`reply-${otherUserId}`} ref={textRef} className="message-text" value={text}
            maxLength={MAX_LENGTH} onChange={(e) => setText(e.target.value)}
            placeholder={viewer === "patient" ? "Write a reply..." : "Write a follow-up..."} />
          <div className="row-sm">
            <button type="submit" className="button primary" disabled={sending || !thread}>
              {sending ? "Sending..." : "Send"}
            </button>
          </div>
        </form>
      )}
      {error && <p className="error-text" role="alert">{error}</p>}
    </section>
  );
}
