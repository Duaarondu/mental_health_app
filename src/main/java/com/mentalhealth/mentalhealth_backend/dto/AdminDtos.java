package com.mentalhealth.mentalhealth_backend.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Request and response bodies for /api/admin. Never includes passwords or private (encrypted) text. */
public final class AdminDtos {

    private AdminDtos() {
    }

    /** The admin report: counts only, no personal content. */
    public record SummaryDto(
            LocalDateTime generatedAt,
            long patients,
            long anonymousUsers,
            long therapists,
            long therapistsWaiting,
            long admins,
            long suspendedAccounts,
            long upcomingSessions,
            long completedSessions,
            long cancelledSessions,
            long sessionsNext7Days,
            long openCrisisAlerts,
            long moodCheckInsLast7Days,
            long followUpMessagesLast7Days,
            long aiChatsLast7Days,
            long aiMessagesLast7Days,
            long aiCrisisFlagsLast7Days,
            long journalCrisisFlagsLast7Days,
            long callsLast7Days,
            List<WeekCount> newAccountsByWeek) {
    }

    /** weekStart = the Monday of that week. */
    public record WeekCount(LocalDate weekStart, long count) {
    }

    public record TherapistDto(
            Integer id,
            String name,
            String username,
            String specializations,
            boolean verified,
            boolean active,
            LocalDateTime joinedAt,
            LocalDateTime verifiedAt,
            String verifiedBy) {
    }

    public record UserRowDto(
            Integer id,
            String username,
            String name,
            String role,
            boolean active,
            boolean verified,
            LocalDateTime joinedAt) {
    }

    public record LogEntryDto(
            Integer id,
            String admin,
            String action,
            String targetTable,
            Integer targetId,
            String details,
            LocalDateTime at) {
    }

    /** Optional reason, saved in the activity log. */
    public record ReasonRequest(String reason) {
    }
}
