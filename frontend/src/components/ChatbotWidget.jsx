import { useEffect, useRef, useState } from "react";
import { deleteChat, getChat, getChats, sendChatMessage } from "../api.js";

const MAX_LENGTH = 1000;
const GREETING =
  "Hi, I'm the MindCare Assistant. I can listen, share coping ideas, and help you find your way around MindCare. " +
  "What's on your mind?";

const NOTICE =
  "Replies are written by Google's Gemini AI, so what you type is sent to Google. Chats are stored " +
  "encrypted for 30 days and you can delete them any time. Nobody, including your therapist, monitors " +
  "this chat. Please leave out names and other personal details.";

// The AI assistant: a round button in the bottom-right corner that opens a chat panel (patients only).
export default function ChatbotWidget({ onCrisis }) {
  const [open, setOpen] = useState(false);
  const [chatId, setChatId] = useState(null);
  const [messages, setMessages] = useState([]);
  const [text, setText] = useState("");
  const [sending, setSending] = useState(false);
  const [crisis, setCrisis] = useState(false);
  const [error, setError] = useState("");
  const [loaded, setLoaded] = useState(false); // started loading the latest chat
  const [ready, setReady] = useState(false); // finished loading: safe to send
  const [announce, setAnnounce] = useState(""); // read out by screen readers
  const listRef = useRef(null);
  const inputRef = useRef(null);
  const buttonRef = useRef(null);
  const sendingRef = useRef(false); // blocks a second send before React re-renders

  // Open: pick up the most recent chat (kept for 30 days)
  useEffect(() => {
    if (!open || loaded) return;
    setLoaded(true);
    getChats()
      .then((chats) => (chats.length ? getChat(chats[0].id) : null))
      .then((chat) => {
        if (chat) {
          setChatId(chat.id);
          setMessages(chat.messages);
          if (chat.crisis) setCrisis(true); // keep showing 988 after a recent crisis message
        }
      })
      .catch(() => setError("Couldn't load your last chat. You can still start a new one."))
      .finally(() => setReady(true));
  }, [open, loaded]);

  useEffect(() => {
    if (open) inputRef.current?.focus();
  }, [open]);

  // Escape closes the panel wherever focus is (but not while the crisis window is open on top)
  useEffect(() => {
    if (!open) return;
    function onKey(e) {
      if (e.key === "Escape" && !document.querySelector(".modal-backdrop, [role='dialog'][aria-modal='true']")) close();
    }
    window.addEventListener("keydown", onKey, true); // capture: runs before the crisis window closes itself
    return () => window.removeEventListener("keydown", onKey, true);
  }, [open]);

  useEffect(() => {
    const list = listRef.current;
    if (list) list.scrollTop = list.scrollHeight;
  }, [messages, sending, crisis]);

  function close() {
    setOpen(false);
    buttonRef.current?.focus();
  }

  async function send(e) {
    e.preventDefault();
    const content = text.trim();
    if (!content || sendingRef.current || !ready) return;
    sendingRef.current = true;
    setSending(true);
    setError("");
    setAnnounce("The assistant is typing.");
    // Show the message straight away; the server's copy replaces it
    const pending = { id: `pending-${Date.now()}`, sender: "User", content };
    setMessages((m) => [...m, pending]);
    setText("");
    try {
      const r = await sendChatMessage(chatId, content);
      setChatId(r.conversationId);
      setMessages((m) => [...m.filter((x) => x.id !== pending.id), r.userMessage, r.reply]);
      setAnnounce(`The assistant replied: ${r.reply.content}`);
      if (r.crisis) setCrisis(true);
    } catch (err) {
      setMessages((m) => m.filter((x) => x.id !== pending.id));
      setText(content); // give the text back so nothing is lost
      setAnnounce("");
      if (err.status === 404) {
        // This chat expired or was deleted elsewhere: start a fresh one
        setChatId(null);
        setMessages([]);
        setError("That chat has ended. Send your message again to start a new one.");
      } else {
        setError(err.message);
      }
    } finally {
      sendingRef.current = false;
      setSending(false);
    }
  }

  async function clearChat() {
    if (sending || !ready) return;
    if (chatId && !window.confirm("Delete this conversation? This can't be undone.")) return;
    try {
      if (chatId) await deleteChat(chatId);
      setChatId(null);
      setMessages([]);
      setCrisis(false);
      setError("");
      inputRef.current?.focus();
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <>
      {open && (
        <section id="chatbot-panel" className="chatbot-panel" role="dialog" aria-label="MindCare Assistant">
          <header className="chatbot-head">
            <div>
              <h2>MindCare Assistant</h2>
              <p>AI, not a therapist. In an emergency call or text <a href="tel:988">988</a>.</p>
            </div>
            <div className="chatbot-head-actions">
              <button type="button" className="chatbot-icon-button" onClick={clearChat} disabled={sending || !ready}
                title="Start a new chat" aria-label="Start a new chat (deletes this one)">
                <NewChatIcon />
              </button>
              <button type="button" className="chatbot-icon-button" onClick={close} aria-label="Close">
                <CloseIcon />
              </button>
            </div>
          </header>

          <p className="sr-only" aria-live="polite">{announce}</p>
          <ol className="chatbot-messages" ref={listRef} aria-label="Conversation">
            <li className="chatbot-notice">
              <p>{NOTICE}</p>
            </li>
            <li className="from-them"><p className="bubble">{GREETING}</p></li>
            {messages.map((m) => (
              <li key={m.id} className={m.sender === "User" ? "from-me" : "from-them"}>
                <p className="bubble">{m.content}</p>
              </li>
            ))}
            {(sending || !ready) && (
              <li className="from-them">
                <p className="bubble typing" aria-hidden="true"><span /><span /><span /></p>
                <span className="sr-only">{ready ? "The assistant is typing" : "Loading your chat"}</span>
              </li>
            )}
          </ol>

          {crisis && (
            <div className="chatbot-crisis" role="alert">
              <strong>You don't have to go through this alone.</strong>
              <div className="row-sm">
                <a className="button crisis-solid small" href="tel:988">Call 988</a>
                <a className="button crisis-solid small" href="sms:988">Text 988</a>
                <button type="button" className="button outline small" onClick={onCrisis}>More support options</button>
              </div>
            </div>
          )}

          {error && <p className="error-text chatbot-error" role="alert">{error}</p>}

          <form className="chatbot-form" onSubmit={send}>
            <label htmlFor="chatbot-input" className="sr-only">Message the assistant</label>
            <textarea id="chatbot-input" ref={inputRef} rows={2} value={text} maxLength={MAX_LENGTH}
              placeholder="Type a message..." onChange={(e) => setText(e.target.value)}
              onKeyDown={(e) => {
                // Enter sends, Shift+Enter = new line; not while an input method (e.g. Japanese) is composing
                if (e.key === "Enter" && !e.shiftKey && !e.nativeEvent.isComposing && e.keyCode !== 229) send(e);
              }} />
            {text.length > MAX_LENGTH - 200 && (
              <small className="muted chatbot-count" aria-live="polite">{text.length} / {MAX_LENGTH}</small>
            )}
            <button type="submit" className="button primary" disabled={sending || !ready || !text.trim()}>Send</button>
          </form>
        </section>
      )}

      <button type="button" ref={buttonRef} className={`chatbot-launcher${open ? " open" : ""}`}
        onClick={() => (open ? close() : setOpen(true))}
        aria-label={open ? "Close the assistant" : "Chat with the MindCare Assistant"} aria-expanded={open}
        aria-controls="chatbot-panel">
        {open ? <CloseIcon size={26} /> : <ChatIcon />}
      </button>
    </>
  );
}

function ChatIcon() {
  return (
    <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"
      strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M21 12a8 8 0 0 1-11.6 7.1L4 20l1-4.6A8 8 0 1 1 21 12Z" />
      <path d="M8.5 12h.01M12 12h.01M15.5 12h.01" strokeWidth="2.6" />
    </svg>
  );
}

function CloseIcon({ size = 20 }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2"
      strokeLinecap="round" aria-hidden="true">
      <path d="M6 6l12 12M18 6 6 18" />
    </svg>
  );
}

function NewChatIcon() {
  return (
    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"
      strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M12 20h9" />
      <path d="M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4Z" />
    </svg>
  );
}
