// All calls to the Spring Boot backend live in this one file.
// In development, Vite forwards /api/... to http://localhost:8080 (see vite.config.js).
// Login uses a session cookie, which the browser sends automatically.

const API = "/api";

async function request(path, { method = "GET", body, timeoutMs } = {}) {
  // Optional time limit, so a server that's still starting up can't leave a screen waiting forever
  const controller = timeoutMs ? new AbortController() : null;
  const timer = controller ? setTimeout(() => controller.abort(), timeoutMs) : null;
  let res;
  try {
    res = await fetch(`${API}${path}`, {
      method,
      credentials: "same-origin",
      headers: body !== undefined ? { "Content-Type": "application/json" } : undefined,
      body: body !== undefined ? JSON.stringify(body) : undefined,
      signal: controller?.signal,
    });
  } catch {
    throw new Error("Could not reach the server. Please try again in a moment.");
  } finally {
    if (timer) clearTimeout(timer);
  }

  const text = await res.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = text; // plain-text responses like /api/home
    }
  }

  if (!res.ok) {
    // Logged out behind our back (session expired, server restarted): tell App to show the login page.
    // /auth/... calls handle their own 401s (wrong password, "not signed in yet").
    if (res.status === 401 && !path.startsWith("/auth/")) {
      window.dispatchEvent(new Event("mindcare:session-ended"));
    }
    const message =
      (data && typeof data === "object" && data.error) ||
      (res.status === 401 ? "Please sign in." : `Something went wrong (error ${res.status}).`);
    const error = new Error(message);
    error.status = res.status;
    throw error;
  }
  return data;
}

// ---------- Auth ----------

// The logged-in user, or null if nobody is signed in.
// Gives up after 10 seconds (throws) if the server doesn't answer, e.g. while it's waking up.
export async function getMe() {
  try {
    return await request("/auth/me", { timeoutMs: 10000 });
  } catch (err) {
    if (err.status === 401) return null;
    throw err;
  }
}

// accountType: "patient" | "therapist"
export const login = (username, password, accountType) =>
  request("/auth/login", { method: "POST", body: { username, password, accountType } });

// { username, password, firstName, lastName, accountType, specializations }
export const register = (details) => request("/auth/register", { method: "POST", body: details });

// Returns { user, username, recoveryCode }
export const startAnonymous = (nickname) =>
  request("/auth/anonymous", { method: "POST", body: { nickname } });

export const logout = () => request("/auth/logout", { method: "POST" });

// ---------- Public info ----------

export const getWelcome = () => request("/home");
export const getResources = () => request("/resources");
export const getTherapists = () => request("/therapists");

// ---------- Appointments ----------

export const getAppointments = () => request("/appointments");

// scheduledTime like "2026-11-20T15:00", duration 30 or 50
export const bookAppointment = (therapistId, scheduledTime, duration) =>
  request("/appointments", { method: "POST", body: { therapistId, scheduledTime, duration } });

export const cancelAppointment = (id) => request(`/appointments/${id}/cancel`, { method: "POST" });

// ---------- Crisis ----------

// Patient taps "Let my therapist know". Returns { notified, therapistNames }
export const sendCrisisAlert = () => request("/crisis/alert", { method: "POST" });

// Therapist dashboard
export const getCrisisAlerts = () => request("/therapist/alerts");
export const resolveCrisisAlert = (clientId) =>
  request(`/therapist/alerts/${clientId}/resolve`, { method: "POST" });

// ---------- Mood check-ins & journal (patients) ----------

// Newest first: [{ id, entryDate, moodScore, content }]
export const getJournal = () => request("/journal");

// moodScore 1-5. Leave content empty for a quick mood check-in.
export const addJournalEntry = (moodScore, content = "") =>
  request("/journal", { method: "POST", body: { moodScore, content } });

export const deleteJournalEntry = (id) => request(`/journal/${id}`, { method: "DELETE" });

// ---------- Follow-up messages (patient <-> therapist) ----------

// [{ otherUserId, otherName, lastMessage, lastFromMe, lastAt, unread }]
export const getMessageThreads = () => request("/messages");

// { otherUserId, otherName, canReply, replyNote, messages: [{ id, fromMe, senderName, content, sentAt }] }
export const getMessageThread = (otherUserId) => request(`/messages/${otherUserId}`);

export const sendMessage = (otherUserId, content) =>
  request(`/messages/${otherUserId}`, { method: "POST", body: { content } });

// ---------- AI assistant (patients) ----------

// [{ id, title, startedAt, lastMessageAt }], newest first
export const getChats = () => request("/chatbot/conversations");

// { id, title, aiAvailable, messages: [{ id, sender: "User" | "Assistant", content, createdAt }] }
export const getChat = (id) => request(`/chatbot/conversations/${id}`);

// conversationId null = new chat. -> { conversationId, userMessage, reply, crisis }
export const sendChatMessage = (conversationId, content) =>
  request("/chatbot/messages", { method: "POST", body: { conversationId, content } });

export const deleteChat = (id) => request(`/chatbot/conversations/${id}`, { method: "DELETE" });
