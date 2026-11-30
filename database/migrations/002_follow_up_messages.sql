-- Run this ONCE on an existing database (Cloud SQL Studio, or your local MySQL) before
-- deploying the follow-up messaging feature. New databases get it from schema.sql.
USE mental_health_db;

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
