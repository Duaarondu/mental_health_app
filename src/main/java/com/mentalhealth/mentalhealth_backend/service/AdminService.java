package com.mentalhealth.mentalhealth_backend.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mentalhealth.mentalhealth_backend.dto.AdminDtos.LogEntryDto;
import com.mentalhealth.mentalhealth_backend.dto.AdminDtos.SummaryDto;
import com.mentalhealth.mentalhealth_backend.dto.AdminDtos.TherapistDto;
import com.mentalhealth.mentalhealth_backend.dto.AdminDtos.UserRowDto;
import com.mentalhealth.mentalhealth_backend.dto.AdminDtos.WeekCount;
import com.mentalhealth.mentalhealth_backend.dto.CrisisDtos.AdminCrisisAlertDto;
import com.mentalhealth.mentalhealth_backend.dto.NoteDtos.NotedPatientDto;
import com.mentalhealth.mentalhealth_backend.dto.NoteDtos.PatientNotesDto;
import com.mentalhealth.mentalhealth_backend.model.AdminActionLog;
import com.mentalhealth.mentalhealth_backend.model.AppointmentStatus;
import com.mentalhealth.mentalhealth_backend.model.ChatSender;
import com.mentalhealth.mentalhealth_backend.model.Role;
import com.mentalhealth.mentalhealth_backend.model.TherapistProfile;
import com.mentalhealth.mentalhealth_backend.model.User;
import com.mentalhealth.mentalhealth_backend.repository.AdminActionLogRepository;
import com.mentalhealth.mentalhealth_backend.repository.TherapistProfileRepository;
import com.mentalhealth.mentalhealth_backend.repository.UserRepository;
import com.mentalhealth.mentalhealth_backend.security.UserSessions;

import jakarta.persistence.EntityManager;

/**
 * What admins can do: see the report, verify therapists, suspend or restore accounts, and read
 * the activity log. Every change is written to ADMIN_ACTION_LOG.
 *
 * Admins never see private content: journals, messages and AI chats stay encrypted and are only
 * ever counted, never read. The one exception is clinical notes, which admins can read for
 * oversight; every time they do, it is written to the activity log.
 */
@Service
@Transactional
public class AdminService {

    static final int MAX_USERS_LISTED = 200;
    static final int REPORT_WEEKS = 8;
    static final int MAX_REASON_LENGTH = 500;

    private final UserRepository users;
    private final TherapistProfileRepository therapistProfiles;
    private final AdminActionLogRepository log;
    private final UserSessions userSessions;
    private final EntityManager em;
    private final ClinicalNotesService clinicalNotes;
    private final CrisisService crisisService;
    private final ZoneId zone;

    public AdminService(UserRepository users, TherapistProfileRepository therapistProfiles,
            AdminActionLogRepository log, UserSessions userSessions, EntityManager em,
            ClinicalNotesService clinicalNotes, CrisisService crisisService,
            @Value("${app.time-zone:America/New_York}") String timeZone) {
        this.users = users;
        this.therapistProfiles = therapistProfiles;
        this.log = log;
        this.userSessions = userSessions;
        this.em = em;
        this.clinicalNotes = clinicalNotes;
        this.crisisService = crisisService;
        this.zone = ZoneId.of(timeZone);
    }

    // ---------- Report ----------

    @Transactional(readOnly = true)
    public SummaryDto summary(Integer adminId) {
        requireAdmin(adminId);
        LocalDateTime now = now();
        LocalDateTime weekAgo = now.minusDays(7);

        long therapistsWaiting = count("select count(u) from User u where u.role = :role"
                + " and (u.isVerified = false or u.isVerified is null)", Map.of("role", Role.THERAPIST));

        return new SummaryDto(
                now,
                users.countByRole(Role.CLIENT),
                users.countByRole(Role.ANONYMOUS),
                users.countByRole(Role.THERAPIST),
                therapistsWaiting,
                users.countByRole(Role.ADMIN),
                users.countSuspended(),
                count("select count(a) from Appointment a where a.status = :s and a.scheduledTime > :now",
                        Map.of("s", AppointmentStatus.Scheduled, "now", now)),
                count("select count(a) from Appointment a where a.status = :s",
                        Map.of("s", AppointmentStatus.Completed)),
                count("select count(a) from Appointment a where a.status = :s",
                        Map.of("s", AppointmentStatus.Cancelled)),
                count("select count(a) from Appointment a where a.status = :s and a.scheduledTime > :now"
                        + " and a.scheduledTime <= :until",
                        Map.of("s", AppointmentStatus.Scheduled, "now", now, "until", now.plusDays(7))),
                count("select count(p) from ClientProfile p where p.isCrisisActive = true", Map.of()),
                count("select count(j) from JournalEntry j where j.entryDate >= :since", Map.of("since", weekAgo)),
                count("select count(m) from FollowUpMessage m where m.sentAt >= :since", Map.of("since", weekAgo)),
                count("select count(c) from ChatbotConversation c where c.startedAt >= :since",
                        Map.of("since", weekAgo)),
                count("select count(m) from ChatbotMessage m where m.createdAt >= :since",
                        Map.of("since", weekAgo)),
                count("select count(m) from ChatbotMessage m where m.createdAt >= :since and m.flaggedCrisis = true"
                        + " and m.sender = :sender", Map.of("since", weekAgo, "sender", ChatSender.User)),
                count("select count(j) from JournalEntry j where j.entryDate >= :since and j.flaggedCrisis = true",
                        Map.of("since", weekAgo)),
                count("select count(c) from CallSession c where c.createdAt >= :since", Map.of("since", weekAgo)),
                // USER.createdAt is filled in with the server's own clock, so weeks use that clock too
                newAccountsByWeek(LocalDate.now()));
    }

    /** New accounts per week for the last REPORT_WEEKS weeks (Monday to Sunday), oldest first. */
    private List<WeekCount> newAccountsByWeek(LocalDate today) {
        LocalDate thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate firstMonday = thisMonday.minusWeeks(REPORT_WEEKS - 1);
        Map<LocalDate, Long> perWeek = new LinkedHashMap<>();
        for (int i = 0; i < REPORT_WEEKS; i++) {
            perWeek.put(firstMonday.plusWeeks(i), 0L);
        }
        for (LocalDateTime created : users.createdSince(firstMonday.atStartOfDay())) {
            if (created == null) {
                continue;
            }
            LocalDate monday = created.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            perWeek.computeIfPresent(monday, (k, v) -> v + 1);
        }
        List<WeekCount> out = new ArrayList<>();
        perWeek.forEach((week, n) -> out.add(new WeekCount(week, n)));
        return out;
    }

    private long count(String jpql, Map<String, Object> params) {
        var query = em.createQuery(jpql, Long.class);
        params.forEach(query::setParameter);
        Long n = query.getSingleResult();
        return n == null ? 0 : n;
    }

    // ---------- Therapists ----------

    /** All therapists, waiting for verification first, then newest first. */
    @Transactional(readOnly = true)
    public List<TherapistDto> therapists(Integer adminId) {
        requireAdmin(adminId);
        List<TherapistDto> out = new ArrayList<>();
        for (User t : users.findByRoleNewestFirst(Role.THERAPIST)) {
            out.add(toTherapistDto(t));
        }
        out.sort((a, b) -> Boolean.compare(a.verified(), b.verified())); // stable: keeps newest first
        return out;
    }

    public TherapistDto verifyTherapist(Integer adminId, Integer therapistId) {
        User admin = requireAdmin(adminId);
        User t = requireTherapist(therapistId);
        if (Boolean.TRUE.equals(t.getIsVerified())) {
            return toTherapistDto(t);
        }
        if (!t.isActiveAccount()) {
            throw ApiException.badRequest("Restore this account before verifying it.");
        }
        t.setIsVerified(true);
        TherapistProfile profile = therapistProfiles.findById(t.getUserId())
                .orElseGet(() -> therapistProfiles.save(new TherapistProfile(t.getUserId(), "")));
        profile.setVerifiedBy(admin.getUserId());
        profile.setVerifiedAt(now());
        record(admin, "VerifyTherapist", t, "Verified " + t.getDisplayName() + " (" + t.getUsername() + ")");
        return toTherapistDto(t);
    }

    /** Patients can no longer book this therapist. Sessions already booked are kept. */
    public TherapistDto revokeVerification(Integer adminId, Integer therapistId, String reason) {
        User admin = requireAdmin(adminId);
        User t = requireTherapist(therapistId);
        if (!Boolean.TRUE.equals(t.getIsVerified())) {
            return toTherapistDto(t);
        }
        t.setIsVerified(false);
        therapistProfiles.findById(t.getUserId()).ifPresent(p -> {
            p.setVerifiedBy(null);
            p.setVerifiedAt(null);
        });
        record(admin, "RevokeVerification", t, withReason("Removed verification from " + t.getDisplayName()
                + " (" + t.getUsername() + ")", reason));
        return toTherapistDto(t);
    }

    // ---------- Accounts ----------

    /** Search by username or name; empty search = newest accounts. At most 200 results. */
    @Transactional(readOnly = true)
    public List<UserRowDto> users(Integer adminId, String query) {
        requireAdmin(adminId);
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.length() > 50) {
            q = q.substring(0, 50);
        }
        var page = PageRequest.of(0, MAX_USERS_LISTED);
        List<User> found = q.isEmpty() ? users.newest(page) : users.search("%" + escapeLike(q) + "%", page);
        return found.stream().map(AdminService::toUserRow).toList();
    }

    /** Blocks sign-in and signs the person out everywhere. Admin accounts can't be suspended here. */
    public UserRowDto suspend(Integer adminId, Integer userId, String reason) {
        User admin = requireAdmin(adminId);
        User u = users.findById(userId).orElseThrow(() -> ApiException.notFound("Account not found."));
        if (u.getUserId().equals(admin.getUserId())) {
            throw ApiException.badRequest("You can't suspend your own account.");
        }
        if (u.isAdmin()) {
            throw ApiException.badRequest("Admin accounts can't be suspended here.");
        }
        if (!u.isActiveAccount()) {
            return toUserRow(u);
        }
        u.setIsActive(false);
        int ended = userSessions.endAllFor(u.getUsername());
        record(admin, "SuspendUser", u, withReason("Suspended " + u.getDisplayName() + " (" + u.getUsername()
                + "); signed out of " + ended + " session" + (ended == 1 ? "" : "s"), reason));
        return toUserRow(u);
    }

    public UserRowDto restore(Integer adminId, Integer userId) {
        User admin = requireAdmin(adminId);
        User u = users.findById(userId).orElseThrow(() -> ApiException.notFound("Account not found."));
        if (u.isActiveAccount()) {
            return toUserRow(u);
        }
        u.setIsActive(true);
        record(admin, "RestoreUser", u, "Restored " + u.getDisplayName() + " (" + u.getUsername() + ")");
        return toUserRow(u);
    }

    // ---------- Crisis alerts ----------

    /** Every open crisis alert, including patients who have no therapist yet. */
    @Transactional(readOnly = true)
    public List<AdminCrisisAlertDto> crisisAlerts(Integer adminId) {
        requireAdmin(adminId);
        return crisisService.openAlerts();
    }

    /** The admin (or someone they asked) has followed up. Logged with the optional note. */
    public void resolveCrisisAlert(Integer adminId, Integer clientId, String note) {
        User admin = requireAdmin(adminId);
        User client = users.findById(clientId == null ? -1 : clientId)
                .orElseThrow(() -> ApiException.notFound("Account not found."));
        if (!crisisService.resolveAsAdmin(clientId)) {
            throw ApiException.badRequest("There's no open crisis alert for this person.");
        }
        record(admin, "ResolveCrisisAlert", "USER", client.getUserId(),
                withReason("Closed the crisis alert for " + client.getDisplayName() + " (" + client.getUsername() + ")", note));
    }

    // ---------- Clinical notes ----------

    /** Patients who have notes, with counts only. Reading the notes is a separate, logged step. */
    @Transactional(readOnly = true)
    public List<NotedPatientDto> patientsWithNotes(Integer adminId) {
        requireAdmin(adminId);
        return clinicalNotes.patientsWithNotes();
    }

    /** Opens a patient's notes. Every view is written to the activity log. */
    public PatientNotesDto readClinicalNotes(Integer adminId, Integer clientId, String reason) {
        User admin = requireAdmin(adminId);
        PatientNotesDto result = clinicalNotes.notesForAdmin(clientId);
        record(admin, "ViewClinicalNotes", "SESSION_NOTES", result.clientId(),
                withReason("Read " + result.notes().size() + " clinical note"
                        + (result.notes().size() == 1 ? "" : "s") + " for " + result.clientName(), reason));
        return result;
    }

    // ---------- Activity log ----------

    @Transactional(readOnly = true)
    public List<LogEntryDto> activity(Integer adminId) {
        requireAdmin(adminId);
        return log.findTop100ByOrderByCreatedAtDescLogIdDesc().stream()
                .map(l -> new LogEntryDto(l.getLogId(), l.getAdmin().getDisplayName(), l.getActionType(),
                        l.getTargetTable(), l.getTargetRecordId(), l.getActionDetails(), l.getCreatedAt()))
                .toList();
    }

    // ---------- helpers ----------

    private User requireAdmin(Integer adminId) {
        return users.findById(adminId == null ? -1 : adminId)
                .filter(User::isAdmin)
                .filter(User::isActiveAccount)
                .orElseThrow(() -> ApiException.forbidden("Admins only."));
    }

    private User requireTherapist(Integer therapistId) {
        return users.findById(therapistId == null ? -1 : therapistId)
                .filter(User::isTherapist)
                .orElseThrow(() -> ApiException.notFound("Therapist not found."));
    }

    private void record(User admin, String action, User target, String details) {
        record(admin, action, "USER", target.getUserId(), details);
    }

    /** targetRecordId: for SESSION_NOTES it is the patient's userId (the notes read were all of theirs). */
    private void record(User admin, String action, String targetTable, Integer targetRecordId, String details) {
        AdminActionLog entry = new AdminActionLog();
        entry.setAdmin(admin);
        entry.setActionType(action);
        entry.setTargetTable(targetTable);
        entry.setTargetRecordId(targetRecordId);
        entry.setActionDetails(details);
        entry.setCreatedAt(now());
        log.save(entry);
    }

    private static String withReason(String details, String reason) {
        String r = reason == null ? "" : reason.strip();
        if (r.isEmpty()) {
            return details;
        }
        if (r.length() > MAX_REASON_LENGTH) {
            r = r.substring(0, MAX_REASON_LENGTH);
        }
        return details + ". Reason: " + r;
    }

    /** % and _ typed in the search box would act as wildcards, so they're left out. */
    private static String escapeLike(String s) {
        return s.replace("\\", "").replace("%", "").replace("_", "");
    }

    private TherapistDto toTherapistDto(User t) {
        TherapistProfile p = therapistProfiles.findById(t.getUserId()).orElse(null);
        String verifiedBy = p == null || p.getVerifiedBy() == null ? null
                : users.findById(p.getVerifiedBy()).map(User::getDisplayName).orElse(null);
        return new TherapistDto(t.getUserId(), t.getDisplayName(), t.getUsername(),
                p == null ? "" : Objects.toString(p.getSpecializations(), ""),
                Boolean.TRUE.equals(t.getIsVerified()), t.isActiveAccount(), t.getCreatedAt(),
                p == null ? null : p.getVerifiedAt(), verifiedBy);
    }

    private static UserRowDto toUserRow(User u) {
        return new UserRowDto(u.getUserId(), u.getUsername(), u.getDisplayName(), u.getRole(),
                u.isActiveAccount(), Boolean.TRUE.equals(u.getIsVerified()), u.getCreatedAt());
    }

    private LocalDateTime now() {
        return LocalDateTime.now(zone).withNano(0);
    }
}
