package com.mentalhealth.mentalhealth_backend.dto;

import java.time.LocalDateTime;
import java.util.List;

public final class CrisisDtos {

    private CrisisDtos() {
    }

    /** notified = false when the patient has no therapist yet. */
    public record CrisisAlertResult(boolean notified, List<String> therapistNames) {
    }

    /**
     * One row on the therapist's dashboard. source: "Button" (the patient asked for help) or
     * "Journal" (our crisis check matched a journal entry; the entry itself stays private).
     */
    public record CrisisAlertDto(Integer clientId, String clientName, String source, LocalDateTime raisedAt) {
    }

    /** One row on the admin dashboard: every open alert, including patients with no therapist yet. */
    public record AdminCrisisAlertDto(Integer clientId, String clientName, String username, String source,
            LocalDateTime raisedAt, List<String> therapistNames) {
    }
}
