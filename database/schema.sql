-- MindCare database schema (designed by Eric, database team).
-- Used for brand-new databases (Docker, a fresh Cloud SQL instance).
-- An EXISTING database is changed with the numbered files in database/migrations/ instead,
-- because CREATE TABLE IF NOT EXISTS skips tables that are already there.

CREATE DATABASE IF NOT EXISTS mental_health_db;
USE mental_health_db;

CREATE TABLE IF NOT EXISTS USER (
    userId INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    passwordHash VARCHAR(255) NOT NULL,
    role VARCHAR(50) NOT NULL,
    firstName VARCHAR(50) NOT NULL,
    lastName VARCHAR(50) NOT NULL,
    isVerified BOOLEAN DEFAULT FALSE,
    isActive BOOLEAN DEFAULT TRUE,
    createdAt TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS CLIENT_PROFILE (
    clientId INT PRIMARY KEY,
    profileData TEXT,
    medicalHistorySummary TEXT,
    isCrisisActive BOOLEAN DEFAULT FALSE,
    crisisSource VARCHAR(20) NULL,
    crisisRaisedAt TIMESTAMP NULL,
    CONSTRAINT fk_client_user FOREIGN KEY (clientId) REFERENCES USER(userId) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS THERAPIST_PROFILE (
    therapistId INT PRIMARY KEY,
    specializations VARCHAR(255),
    credentialData TEXT,
    availabilitySchedule TEXT,
    verifiedBy INT NULL,
    verifiedAt TIMESTAMP NULL,
    CONSTRAINT fk_therapist_user FOREIGN KEY (therapistId) REFERENCES USER(userId) ON DELETE CASCADE,
    CONSTRAINT fk_therapist_verified_by FOREIGN KEY (verifiedBy) REFERENCES USER(userId) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS JOURNAL_ENTRY (
    entryId INT AUTO_INCREMENT PRIMARY KEY,
    clientId INT NOT NULL,
    entryDate TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    moodScore FLOAT NOT NULL,
    encryptedContent TEXT NOT NULL,
    flaggedCrisis BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_journal_client FOREIGN KEY (clientId) REFERENCES USER(userId) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS APPOINTMENT (
    appointmentId INT AUTO_INCREMENT PRIMARY KEY,
    clientId INT NOT NULL,
    therapistId INT NOT NULL,
    scheduledTime TIMESTAMP NOT NULL,
    duration INT NOT NULL,
    status ENUM('Scheduled', 'Cancelled', 'Completed') DEFAULT 'Scheduled',
    CONSTRAINT fk_appt_client FOREIGN KEY (clientId) REFERENCES USER(userId) ON DELETE CASCADE,
    CONSTRAINT fk_appt_therapist FOREIGN KEY (therapistId) REFERENCES USER(userId) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS SESSION_NOTES (
    notesId INT AUTO_INCREMENT PRIMARY KEY,
    appointmentId INT NOT NULL UNIQUE,
    therapistId INT NOT NULL,
    clientId INT NOT NULL,
    encryptedNotes TEXT NOT NULL,
    createdAt TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updatedAt TIMESTAMP NULL,
    CONSTRAINT fk_notes_appointment FOREIGN KEY (appointmentId) REFERENCES APPOINTMENT(appointmentId) ON DELETE CASCADE,
    CONSTRAINT fk_notes_therapist FOREIGN KEY (therapistId) REFERENCES USER(userId) ON DELETE CASCADE,
    CONSTRAINT fk_notes_client FOREIGN KEY (clientId) REFERENCES USER(userId) ON DELETE CASCADE
);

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

-- Follow-up messages between a patient and their therapist (e.g. after a crisis alert).
-- The therapist always writes first. Text is AES-256-GCM encrypted by the app (JOURNAL_KEY).
CREATE TABLE IF NOT EXISTS FOLLOW_UP_MESSAGE (
    messageId INT AUTO_INCREMENT PRIMARY KEY,
    clientId INT NOT NULL,
    therapistId INT NOT NULL,
    senderId INT NOT NULL,
    encryptedContent TEXT NOT NULL,
    sentAt TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    readAt TIMESTAMP NULL,
    CONSTRAINT fk_msg_client FOREIGN KEY (clientId) REFERENCES USER(userId) ON DELETE CASCADE,
    CONSTRAINT fk_msg_therapist FOREIGN KEY (therapistId) REFERENCES USER(userId) ON DELETE CASCADE,
    CONSTRAINT fk_msg_sender FOREIGN KEY (senderId) REFERENCES USER(userId) ON DELETE CASCADE,
    INDEX idx_msg_thread (clientId, therapistId, sentAt)
);
