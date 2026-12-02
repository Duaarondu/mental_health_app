-- Migration 003: next version (admin login, AI chatbot, voice calls). Tables designed by Eric.
-- Run ONCE on the existing live database, BEFORE deploying code that uses these tables:
--   bash database/migrations/run-on-cloud-sql.sh database/migrations/003_next_version.sql
-- New databases get all of this from schema.sql instead.
-- Only adds things: no table or data is dropped.
USE mental_health_db;

-- Admin: suspend accounts, record who verified a therapist
ALTER TABLE USER
    ADD COLUMN isActive BOOLEAN DEFAULT TRUE;

ALTER TABLE THERAPIST_PROFILE
    ADD COLUMN verifiedBy INT NULL,
    ADD COLUMN verifiedAt TIMESTAMP NULL,
    ADD CONSTRAINT fk_therapist_verified_by FOREIGN KEY (verifiedBy) REFERENCES USER(userId) ON DELETE SET NULL;

CREATE TABLE IF NOT EXISTS ADMIN_ACTION_LOG (
    logId INT AUTO_INCREMENT PRIMARY KEY,
    adminUserId INT NOT NULL,
    actionType VARCHAR(100) NOT NULL,
    targetTable VARCHAR(50) NULL,
    targetRecordId INT NULL,
    actionDetails TEXT NULL,
    createdAt TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_admin_log_user FOREIGN KEY (adminUserId) REFERENCES USER(userId) ON DELETE RESTRICT
);

CREATE TABLE IF NOT EXISTS CHATBOT_CONVERSATION (
    conversationId INT AUTO_INCREMENT PRIMARY KEY,
    userId INT NOT NULL,
    title VARCHAR(150) NULL,
    startedAt TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    lastMessageAt TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    expiresAt TIMESTAMP NOT NULL,
    isArchived BOOLEAN DEFAULT FALSE,
    CONSTRAINT fk_chatbot_conv_user FOREIGN KEY (userId) REFERENCES USER(userId) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS CHATBOT_MESSAGE (
    messageId INT AUTO_INCREMENT PRIMARY KEY,
    conversationId INT NOT NULL,
    sender ENUM('User', 'Assistant') NOT NULL,
    encryptedContent TEXT NOT NULL,
    flaggedCrisis BOOLEAN NOT NULL DEFAULT FALSE,
    createdAt TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_chatbot_msg_conv FOREIGN KEY (conversationId) REFERENCES CHATBOT_CONVERSATION(conversationId) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS CALL_SESSION (
    callSessionId INT AUTO_INCREMENT PRIMARY KEY,
    appointmentId INT NOT NULL UNIQUE,
    status ENUM('Initiated', 'Active', 'Ended', 'Missed', 'Failed') NOT NULL DEFAULT 'Initiated',
    startedAt TIMESTAMP NULL,
    endedAt TIMESTAMP NULL,
    createdAt TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_call_session_appt FOREIGN KEY (appointmentId) REFERENCES APPOINTMENT(appointmentId) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS CALL_PARTICIPANT (
    participantId INT AUTO_INCREMENT PRIMARY KEY,
    callSessionId INT NOT NULL,
    userId INT NOT NULL,
    joinedAt TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    leftAt TIMESTAMP NULL,
    CONSTRAINT fk_call_part_session FOREIGN KEY (callSessionId) REFERENCES CALL_SESSION(callSessionId) ON DELETE CASCADE,
    CONSTRAINT fk_call_part_user FOREIGN KEY (userId) REFERENCES USER(userId) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS CALL_SIGNAL (
    signalId INT AUTO_INCREMENT PRIMARY KEY,
    callSessionId INT NOT NULL,
    senderUserId INT NOT NULL,
    recipientUserId INT NOT NULL,
    signalType ENUM('Offer', 'Answer', 'IceCandidate', 'Hangup') NOT NULL,
    payload TEXT NOT NULL,
    createdAt TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    expiresAt TIMESTAMP NOT NULL,
    CONSTRAINT fk_call_signal_session FOREIGN KEY (callSessionId) REFERENCES CALL_SESSION(callSessionId) ON DELETE CASCADE,
    CONSTRAINT fk_call_signal_sender FOREIGN KEY (senderUserId) REFERENCES USER(userId) ON DELETE CASCADE,
    CONSTRAINT fk_call_signal_recipient FOREIGN KEY (recipientUserId) REFERENCES USER(userId) ON DELETE CASCADE
);
