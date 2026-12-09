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

// accountType: "patient" | "therapist" | "admin"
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

// Therapist dashboard: [{ clientId, clientName, source: "Button" | "Journal", raisedAt }]
export const getCrisisAlerts = () => request("/therapist/alerts");
export const resolveCrisisAlert = (clientId) =>
  request(`/therapist/alerts/${clientId}/resolve`, { method: "POST" });

// ---------- Mood check-ins & journal (patients) ----------

// Newest first: [{ id, entryDate, moodScore, content, flagged }]
export const getJournal = () => request("/journal");

// moodScore 1-5. Leave content empty for a quick mood check-in.
// -> { id, entryDate, moodScore, content, flagged, careTeamNotified: ["Dr. Lee"] }
// flagged = our crisis check (on the server) matched the text; show support right away.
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

// ---------- Admin ----------

// { generatedAt, patients, anonymousUsers, therapists, therapistsWaiting, admins, suspendedAccounts,
//   upcomingSessions, completedSessions, cancelledSessions, sessionsNext7Days, openCrisisAlerts,
//   moodCheckInsLast7Days, followUpMessagesLast7Days, aiChatsLast7Days, aiMessagesLast7Days,
//   aiCrisisFlagsLast7Days, callsLast7Days, newAccountsByWeek: [{ weekStart, count }] }
export const getAdminSummary = () => request("/admin/summary");

// [{ id, name, username, specializations, verified, active, joinedAt, verifiedAt, verifiedBy }]
export const getAdminTherapists = () => request("/admin/therapists");
export const verifyTherapist = (id) => request(`/admin/therapists/${id}/verify`, { method: "POST" });
export const revokeTherapist = (id, reason) =>
  request(`/admin/therapists/${id}/revoke`, { method: "POST", body: { reason } });

// [{ id, username, name, role, active, verified, joinedAt }]
export const searchUsers = (q) => request(`/admin/users?q=${encodeURIComponent(q || "")}`);
export const suspendUser = (id, reason) =>
  request(`/admin/users/${id}/suspend`, { method: "POST", body: { reason } });
export const restoreUser = (id) => request(`/admin/users/${id}/restore`, { method: "POST" });

// [{ id, admin, action, targetTable, targetId, details, at }], newest first
export const getAdminActivity = () => request("/admin/activity");

// [{ clientId, clientName, username, source: "Button" | "Journal", raisedAt, therapistNames }]
export const getAdminCrisisAlerts = () => request("/admin/crisis-alerts");
export const resolveAdminCrisisAlert = (clientId, reason) =>
  request(`/admin/crisis-alerts/${clientId}/resolve`, { method: "POST", body: { reason } });

// Patients who have clinical notes (counts only): [{ clientId, clientName, username, noteCount, lastNoteAt }]
export const getAdminNotedPatients = () => request("/admin/notes");
// Opens the notes. Every call is written to the activity log, with the reason.
export const readPatientNotesAsAdmin = (clientId, reason) =>
  request(`/admin/patients/${clientId}/notes`, { method: "POST", body: { reason } });

// ---------- Clinical notes (therapists) ----------

// [{ clientId, clientName, lastSession, nextSession, noteCount, crisisOpen }]
export const getMyPatients = () => request("/therapist/patients");

// { clientId, clientName, crisisOpen,
//   notes: [{ id, appointmentId, sessionTime, sessionLength, authorId, authorName, mine, content, createdAt, updatedAt }],
//   mySessions: [{ appointmentId, scheduledTime, duration, status, hasNote }] }
export const getPatientNotes = (clientId) => request(`/therapist/patients/${clientId}/notes`);

export const saveSessionNote = (appointmentId, content) =>
  request(`/therapist/appointments/${appointmentId}/note`, { method: "PUT", body: { content } });

// ---------- Voice calls ----------

// -> { callId, role: "patient" | "therapist", otherName, otherInCall, otherConnectionId, myConnectionId,
//      iceServers, startsAt, endsAt }
export const joinCall = (appointmentId) =>
  request(`/calls/appointments/${appointmentId}/join`, { method: "POST" });

// -> { status, meInCall, otherInCall, otherConnectionId, signals: [{ id, type, payload }] }
export const getCallState = (callId, after) => request(`/calls/${callId}?after=${after || 0}`);

// type: "Offer" | "Answer" | "IceCandidate" | "Hangup"; payload: an object, sent as JSON text
export const sendCallSignal = (callId, type, payload) =>
  request(`/calls/${callId}/signals`, { method: "POST", body: { type, payload: JSON.stringify(payload) } });

export const leaveCall = (callId) => request(`/calls/${callId}/leave`, { method: "POST" });

// For when the page is closing: the browser still sends this after the tab is gone
export function leaveCallOnClose(callId) {
  try {
    navigator.sendBeacon?.(`${API}/calls/${callId}/leave`);
  } catch {
    // nothing else we can do while the page closes
  }
}

// ---------- Available hours ----------

// -> { days: [{ day: "MONDAY", ranges: [{ start: "09:00", end: "17:00" }] }], usingDefault, timeZone }
export const getMyHours = () => request("/therapist/availability");
export const saveMyHours = (days) => request("/therapist/availability", { method: "PUT", body: { days } });

// -> { therapistId, duration, timeZone, days: [{ date: "2026-12-03", times: ["09:00", "09:15", ...] }] }
export const getOpenTimes = (therapistId, duration) =>
  request(`/therapists/${therapistId}/slots?duration=${duration}`);
