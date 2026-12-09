-- Migration 004: clinical notes and journal crisis alerts.
-- Run on the existing live database BEFORE deploying code that uses these columns:
--   bash database/migrations/run-on-cloud-sql.sh database/migrations/004_notes_and_journal_alerts.sql
-- New databases get all of this from schema.sql instead.
-- Only adds things: no table or data is dropped. Safe to run again.
USE mental_health_db;

-- Clinical notes: the table has been in schema.sql from the start; make sure it exists
CREATE TABLE IF NOT EXISTS SESSION_NOTES (
    notesId INT AUTO_INCREMENT PRIMARY KEY,
    appointmentId INT NOT NULL UNIQUE,
    therapistId INT NOT NULL,
    clientId INT NOT NULL,
    encryptedNotes TEXT NOT NULL,
    createdAt TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notes_appointment FOREIGN KEY (appointmentId) REFERENCES APPOINTMENT(appointmentId) ON DELETE CASCADE,
    CONSTRAINT fk_notes_therapist FOREIGN KEY (therapistId) REFERENCES USER(userId) ON DELETE CASCADE,
    CONSTRAINT fk_notes_client FOREIGN KEY (clientId) REFERENCES USER(userId) ON DELETE CASCADE
);

-- When a note was last edited
SET @sql = IF((SELECT COUNT(*) FROM information_schema.COLUMNS
               WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'SESSION_NOTES' AND COLUMN_NAME = 'updatedAt') = 0,
    'ALTER TABLE `SESSION_NOTES` ADD COLUMN updatedAt TIMESTAMP NULL', 'DO 0');
PREPARE step FROM @sql; EXECUTE step; DEALLOCATE PREPARE step;

-- Journal entries our crisis check matched
SET @sql = IF((SELECT COUNT(*) FROM information_schema.COLUMNS
               WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'JOURNAL_ENTRY' AND COLUMN_NAME = 'flaggedCrisis') = 0,
    'ALTER TABLE `JOURNAL_ENTRY` ADD COLUMN flaggedCrisis BOOLEAN NOT NULL DEFAULT FALSE', 'DO 0');
PREPARE step FROM @sql; EXECUTE step; DEALLOCATE PREPARE step;

-- Where an open crisis alert came from ("Button" or "Journal") and when
SET @sql = IF((SELECT COUNT(*) FROM information_schema.COLUMNS
               WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'CLIENT_PROFILE' AND COLUMN_NAME = 'crisisSource') = 0,
    'ALTER TABLE `CLIENT_PROFILE` ADD COLUMN crisisSource VARCHAR(20) NULL', 'DO 0');
PREPARE step FROM @sql; EXECUTE step; DEALLOCATE PREPARE step;

SET @sql = IF((SELECT COUNT(*) FROM information_schema.COLUMNS
               WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'CLIENT_PROFILE' AND COLUMN_NAME = 'crisisRaisedAt') = 0,
    'ALTER TABLE `CLIENT_PROFILE` ADD COLUMN crisisRaisedAt TIMESTAMP NULL', 'DO 0');
PREPARE step FROM @sql; EXECUTE step; DEALLOCATE PREPARE step;
