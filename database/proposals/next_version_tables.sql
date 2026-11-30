-- MindCare: PROPOSED tables for the next version (AI chatbot, voice calls, admin login).
-- Draft for the database team to review. Not part of schema.sql and not run anywhere yet.
-- Follows the existing conventions: UPPER_CASE tables, camelCase columns, INT ids,
-- foreign keys to USER(userId), and encrypted text for anything a person writes.

USE mental_health_db;

-- =====================================================================
-- 1. ADMIN LOGIN
-- USER.role already allows 'Admin'. Admins verify therapists, suspend accounts,
-- and every admin action is recorded.
-- =====================================================================

ALTER TABLE USER
    ADD COLUMN isActive BOOLEAN NOT NULL DEFAULT TRUE,   -- FALSE = suspended, can't sign in
    ADD COLUMN lastLoginAt TIMESTAMP NULL;

ALTER TABLE THERAPIST_PROFILE
    ADD COLUMN verifiedBy INT NULL,                      -- admin who approved the therapist
    ADD COLUMN verifiedAt TIMESTAMP NULL,
    ADD CONSTRAINT fk_therapist_verified_by FOREIGN KEY (verifiedBy) REFERENCES USER(userId) ON DELETE SET NULL;

CREATE TABLE ADMIN_ACTION_LOG (
    actionId INT AUTO_INCREMENT PRIMARY KEY,
    adminId INT NOT NULL,
    actionType ENUM('VerifyTherapist', 'UnverifyTherapist', 'SuspendUser', 'ReactivateUser', 'Other') NOT NULL,
    targetUserId INT NULL,
    details VARCHAR(255),
    createdAt TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_admin_log_admin FOREIGN KEY (adminId) REFERENCES USER(userId) ON DELETE CASCADE,
    CONSTRAINT fk_admin_log_target FOREIGN KEY (targetUserId) REFERENCES USER(userId) ON DELETE SET NULL,
    INDEX idx_admin_log_time (createdAt)
);

-- The first admin account is created by the app from a secret (like the demo accounts),
-- never with a password written in SQL, because passwords must be stored as BCrypt hashes.

-- =====================================================================
-- 2. AI CHATBOT (bottom-right chat window)
-- One conversation per chat; messages encrypted like the journal.
-- flaggedCrisis marks messages where the bot detected crisis language and showed 988/911.
-- =====================================================================

CREATE TABLE CHATBOT_CONVERSATION (
    conversationId INT AUTO_INCREMENT PRIMARY KEY,
    userId INT NOT NULL,                                 -- patients, including anonymous users
    startedAt TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    lastMessageAt TIMESTAMP NULL,
    CONSTRAINT fk_chat_user FOREIGN KEY (userId) REFERENCES USER(userId) ON DELETE CASCADE,
    INDEX idx_chat_user (userId, lastMessageAt)
);

CREATE TABLE CHATBOT_MESSAGE (
    messageId INT AUTO_INCREMENT PRIMARY KEY,
    conversationId INT NOT NULL,
    sender ENUM('User', 'Assistant') NOT NULL,
    encryptedContent TEXT NOT NULL,                      -- AES-256-GCM, never plain text
    flaggedCrisis BOOLEAN DEFAULT FALSE,
    createdAt TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_chatmsg_conversation FOREIGN KEY (conversationId) REFERENCES CHATBOT_CONVERSATION(conversationId) ON DELETE CASCADE,
    INDEX idx_chatmsg_conversation (conversationId, createdAt)
);

-- =====================================================================
-- 3. VOICE CALLS ("Join call" on a booked appointment)
-- A call belongs to one appointment, so only that patient and therapist can join.
-- Audio goes directly between the two browsers (WebRTC); the database only stores
-- who joined and when, never any recording.
-- =====================================================================

CREATE TABLE CALL_SESSION (
    callId INT AUTO_INCREMENT PRIMARY KEY,
    appointmentId INT NOT NULL UNIQUE,                   -- one call per appointment
    roomCode CHAR(32) NOT NULL UNIQUE,                   -- random, unguessable
    status ENUM('Waiting', 'Active', 'Ended', 'Missed') NOT NULL DEFAULT 'Waiting',
    createdAt TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    startedAt TIMESTAMP NULL,                            -- when the second person joined
    endedAt TIMESTAMP NULL,
    CONSTRAINT fk_call_appointment FOREIGN KEY (appointmentId) REFERENCES APPOINTMENT(appointmentId) ON DELETE CASCADE
);

CREATE TABLE CALL_PARTICIPANT (
    callId INT NOT NULL,
    userId INT NOT NULL,
    joinedAt TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    leftAt TIMESTAMP NULL,
    PRIMARY KEY (callId, userId),
    CONSTRAINT fk_callpart_call FOREIGN KEY (callId) REFERENCES CALL_SESSION(callId) ON DELETE CASCADE,
    CONSTRAINT fk_callpart_user FOREIGN KEY (userId) REFERENCES USER(userId) ON DELETE CASCADE
);

-- Short-lived connection setup messages (WebRTC offer/answer/network candidates) that the
-- two browsers exchange through the backend. Rows are deleted when the call ends.
CREATE TABLE CALL_SIGNAL (
    signalId INT AUTO_INCREMENT PRIMARY KEY,
    callId INT NOT NULL,
    fromUserId INT NOT NULL,
    signalType ENUM('Offer', 'Answer', 'Candidate', 'Hangup') NOT NULL,
    payload TEXT NOT NULL,
    createdAt TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_signal_call FOREIGN KEY (callId) REFERENCES CALL_SESSION(callId) ON DELETE CASCADE,
    CONSTRAINT fk_signal_user FOREIGN KEY (fromUserId) REFERENCES USER(userId) ON DELETE CASCADE,
    INDEX idx_signal_call (callId, signalId)
);
