package com.mentalhealth.mentalhealth_backend.service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mentalhealth.mentalhealth_backend.dto.CrisisDtos.AdminCrisisAlertDto;
import com.mentalhealth.mentalhealth_backend.dto.CrisisDtos.CrisisAlertDto;
import com.mentalhealth.mentalhealth_backend.dto.CrisisDtos.CrisisAlertResult;
import com.mentalhealth.mentalhealth_backend.model.Appointment;
import com.mentalhealth.mentalhealth_backend.model.AppointmentStatus;
import com.mentalhealth.mentalhealth_backend.model.ClientProfile;
import com.mentalhealth.mentalhealth_backend.model.User;
import com.mentalhealth.mentalhealth_backend.repository.AppointmentRepository;
import com.mentalhealth.mentalhealth_backend.repository.ClientProfileRepository;
import com.mentalhealth.mentalhealth_backend.repository.UserRepository;

/**
 * Crisis alerts. An alert is CLIENT_PROFILE.isCrisisActive = true, raised in one of two ways:
 *
 * - "Button": the patient opens "Need help now?" and taps "Let my therapist know".
 * - "Journal": our crisis check (CrisisDetector, run on the server) matched a journal entry.
 *   Only the fact that an entry was flagged is shared; the entry itself stays private.
 *
 * An open alert shows on the dashboard of every therapist the patient has booked with, and on the
 * admin dashboard (so patients with no therapist yet still get a follow-up). Either can close it.
 */
@Service
@Transactional
public class CrisisService {

    public static final String SOURCE_BUTTON = "Button";
    public static final String SOURCE_JOURNAL = "Journal";

    private final ClientProfileRepository clientProfileRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;
    private final ZoneId zone;

    public CrisisService(ClientProfileRepository clientProfileRepository,
            AppointmentRepository appointmentRepository, UserRepository userRepository,
            @Value("${app.time-zone:America/New_York}") String timeZone) {
        this.clientProfileRepository = clientProfileRepository;
        this.appointmentRepository = appointmentRepository;
        this.userRepository = userRepository;
        this.zone = ZoneId.of(timeZone);
    }

    /** The patient tapped "Let my therapist know". */
    public CrisisAlertResult raiseAlert(Integer clientId) {
        return raise(clientId, SOURCE_BUTTON);
    }

    /** Our crisis check matched one of the patient's journal entries. */
    public CrisisAlertResult raiseFromJournal(Integer clientId) {
        return raise(clientId, SOURCE_JOURNAL);
    }

    private CrisisAlertResult raise(Integer clientId, String source) {
        ClientProfile profile = clientProfileRepository.findById(clientId)
                .orElseGet(() -> new ClientProfile(clientId));
        profile.setIsCrisisActive(true);
        profile.setCrisisSource(source); // the most recent signal
        profile.setCrisisRaisedAt(now());
        clientProfileRepository.save(profile);

        List<String> therapists = therapistNamesFor(clientId);
        return new CrisisAlertResult(!therapists.isEmpty(), therapists);
    }

    @Transactional(readOnly = true)
    public List<CrisisAlertDto> alertsFor(Integer therapistId) {
        Map<Integer, User> clients = new LinkedHashMap<>();
        for (Appointment a : appointmentRepository.findForTherapist(therapistId)) {
            if (!notCancelled(a)) {
                continue;
            }
            clients.putIfAbsent(a.getClient().getUserId(), a.getClient());
        }
        return clients.values().stream()
                .map(c -> clientProfileRepository.findById(c.getUserId())
                        .filter(p -> Boolean.TRUE.equals(p.getIsCrisisActive()))
                        .map(p -> new CrisisAlertDto(c.getUserId(), c.getDisplayName(),
                                sourceOf(p), p.getCrisisRaisedAt()))
                        .orElse(null))
                .filter(Objects::nonNull)
                .toList();
    }

    /** The therapist has followed up: clear the alert. Only for their own clients. */
    public void resolve(Integer therapistId, Integer clientId) {
        if (!appointmentRepository.existsActiveBetween(clientId, therapistId, AppointmentStatus.Cancelled)) {
            throw ApiException.forbidden("This person isn't one of your clients.");
        }
        clientProfileRepository.findById(clientId).ifPresent(CrisisService::clear);
    }

    // ---------- Admin (AdminService checks the admin and writes the activity log) ----------

    /** Every open alert, with the therapists who can see it. */
    @Transactional(readOnly = true)
    public List<AdminCrisisAlertDto> openAlerts() {
        return clientProfileRepository.findOpenAlerts().stream()
                .map(p -> userRepository.findById(p.getClientId())
                        .map(u -> new AdminCrisisAlertDto(u.getUserId(), u.getDisplayName(), u.getUsername(),
                                sourceOf(p), p.getCrisisRaisedAt(), therapistNamesFor(u.getUserId())))
                        .orElse(null))
                .filter(Objects::nonNull)
                .toList();
    }

    /** Closes an open alert. Returns false if there was nothing open. */
    public boolean resolveAsAdmin(Integer clientId) {
        return clientProfileRepository.findById(clientId)
                .filter(p -> Boolean.TRUE.equals(p.getIsCrisisActive()))
                .map(p -> {
                    clear(p);
                    return true;
                })
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean isOpen(Integer clientId) {
        return clientProfileRepository.findById(clientId)
                .map(p -> Boolean.TRUE.equals(p.getIsCrisisActive()))
                .orElse(false);
    }

    // ---------- helpers ----------

    private List<String> therapistNamesFor(Integer clientId) {
        return appointmentRepository.findForClient(clientId).stream()
                .filter(CrisisService::notCancelled)
                .map(a -> a.getTherapist().getDisplayName())
                .distinct()
                .toList();
    }

    private static void clear(ClientProfile p) {
        p.setIsCrisisActive(false);
        p.setCrisisSource(null);
        p.setCrisisRaisedAt(null);
    }

    /** Alerts raised before crisisSource existed came from the button. */
    private static String sourceOf(ClientProfile p) {
        return p.getCrisisSource() == null ? SOURCE_BUTTON : p.getCrisisSource();
    }

    /** A cancelled booking doesn't make someone your therapist. */
    private static boolean notCancelled(Appointment a) {
        return a.getStatus() != AppointmentStatus.Cancelled;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(zone).withNano(0);
    }
}
