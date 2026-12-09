package com.mentalhealth.mentalhealth_backend.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Request and response bodies for /api/journal. */
public final class JournalDtos {

    private JournalDtos() {
    }

    /** moodScore 1-5. content may be empty: that's a quick mood check-in. */
    public record NewEntryRequest(Integer moodScore, String content) {
    }

    /**
     * Only ever sent to the patient who wrote it. flagged = our crisis check matched the text.
     * careTeamNotified = the therapists we alerted when this entry was saved (empty when listing).
     */
    public record JournalEntryDto(Integer id, LocalDateTime entryDate, Integer moodScore, String content,
            boolean flagged, List<String> careTeamNotified) {
    }
}
