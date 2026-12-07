package com.mentalhealth.mentalhealth_backend.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mentalhealth.mentalhealth_backend.dto.CallDtos.IceServerDto;
import com.mentalhealth.mentalhealth_backend.dto.CallDtos.JoinDto;
import com.mentalhealth.mentalhealth_backend.dto.CallDtos.SignalDto;
import com.mentalhealth.mentalhealth_backend.dto.CallDtos.StateDto;
import com.mentalhealth.mentalhealth_backend.model.Appointment;
import com.mentalhealth.mentalhealth_backend.model.AppointmentStatus;
import com.mentalhealth.mentalhealth_backend.model.CallParticipant;
import com.mentalhealth.mentalhealth_backend.model.CallSession;
import com.mentalhealth.mentalhealth_backend.model.CallSignal;
import com.mentalhealth.mentalhealth_backend.model.CallStatus;
import com.mentalhealth.mentalhealth_backend.model.SignalType;
import com.mentalhealth.mentalhealth_backend.model.User;
import com.mentalhealth.mentalhealth_backend.repository.AppointmentRepository;
import com.mentalhealth.mentalhealth_backend.repository.CallParticipantRepository;
import com.mentalhealth.mentalhealth_backend.repository.CallSessionRepository;
import com.mentalhealth.mentalhealth_backend.repository.CallSignalRepository;
import com.mentalhealth.mentalhealth_backend.repository.UserRepository;
import com.mentalhealth.mentalhealth_backend.security.RateLimiter;

/**
 * Voice calls for booked sessions.
 *
 * The audio goes directly between the patient's and the therapist's browsers (WebRTC), encrypted.
 * This server only helps them find each other: each browser posts short "signals" (offer, answer,
 * network routes) for the other one, and checks for new ones about once a second. Signals expire
 * after 2 minutes and are deleted.
 *
 * Rules: only the patient and the therapist of the appointment can join, from 10 minutes before
 * the start until 30 minutes after the end, and only while the session is still scheduled.
 */
@Service
@Transactional
public class CallService {

    public static final int JOIN_EARLY_MINUTES = 10;
    public static final int JOIN_LATE_MINUTES = 30;
    static final Duration SIGNAL_LIFETIME = Duration.ofMinutes(2);
    /** A WebRTC offer is a few kilobytes; this leaves plenty of room. */
    public static final int MAX_PAYLOAD_LENGTH = 20_000;
    static final int MAX_SIGNALS_PER_MINUTE = 300;

    private static final Logger log = LoggerFactory.getLogger(CallService.class);

    private final AppointmentRepository appointments;
    private final CallSessionRepository calls;
    private final CallParticipantRepository participants;
    private final CallSignalRepository signals;
    private final UserRepository users;
    private final RateLimiter rateLimiter;
    private final List<IceServerDto> iceServers;
    private final ZoneId zone;

    public CallService(AppointmentRepository appointments, CallSessionRepository calls,
            CallParticipantRepository participants, CallSignalRepository signals, UserRepository users,
            RateLimiter rateLimiter,
            @Value("${app.calls.stun-urls:stun:stun.l.google.com:19302}") String stunUrls,
            @Value("${app.calls.turn-url:}") String turnUrl,
            @Value("${app.calls.turn-username:}") String turnUsername,
            @Value("${app.calls.turn-credential:}") String turnCredential,
            @Value("${app.time-zone:America/New_York}") String timeZone) {
        this.appointments = appointments;
        this.calls = calls;
        this.participants = participants;
        this.signals = signals;
        this.users = users;
        this.rateLimiter = rateLimiter;
        this.zone = ZoneId.of(timeZone);

        List<IceServerDto> servers = new ArrayList<>();
        List<String> stun = Arrays.stream(stunUrls == null ? new String[0] : stunUrls.split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).toList();
        if (!stun.isEmpty()) {
            servers.add(new IceServerDto(stun, null, null));
        }
        // CALL_TURN_URL can list several addresses of the same relay, separated by commas
        // (e.g. UDP, TCP and TLS on port 443, so calls also get through strict school or office networks)
        List<String> turn = Arrays.stream(turnUrl == null ? new String[0] : turnUrl.split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).toList();
        if (!turn.isEmpty()) {
            servers.add(new IceServerDto(turn, blankToNull(turnUsername), blankToNull(turnCredential)));
        }
        this.iceServers = List.copyOf(servers);
    }

    /** Join (or rejoin) the call for an appointment. Creates the call the first time. */
    public JoinDto join(Integer userId, Integer appointmentId) {
        User me = users.findById(userId == null ? -1 : userId)
                .orElseThrow(() -> ApiException.forbidden("Please sign in."));
        // Locked until this transaction ends, so two people joining at once can't both create a call
        Appointment a = appointments.findByIdForUpdate(appointmentId == null ? -1 : appointmentId)
                .filter(x -> isPartOf(x, userId))
                .orElseThrow(() -> ApiException.notFound("Session not found."));
        if (a.getStatus() != AppointmentStatus.Scheduled) {
            throw ApiException.badRequest(a.getStatus() == AppointmentStatus.Cancelled
                    ? "This session was cancelled." : "This session is over.");
        }
        LocalDateTime now = now();
        if (now.isBefore(a.getScheduledTime().minusMinutes(JOIN_EARLY_MINUTES))) {
            throw ApiException.badRequest("You can join from " + JOIN_EARLY_MINUTES
                    + " minutes before the session starts.");
        }
        if (now.isAfter(a.getEndTime().plusMinutes(JOIN_LATE_MINUTES))) {
            throw ApiException.badRequest("This session has ended.");
        }

        CallSession call = calls.findByAppointmentId(a.getAppointmentId()).orElseGet(() -> {
            CallSession c = new CallSession();
            c.setAppointment(a);
            c.setStatus(CallStatus.Initiated);
            c.setCreatedAt(now);
            return calls.save(c);
        });

        // An earlier connection of mine (another tab, or before a reload) is replaced by this one,
        // and signals that were meant for it are thrown away
        for (CallParticipant p : participants.findInCall(call.getCallSessionId())) {
            if (p.getUser().getUserId().equals(userId)) {
                p.setLeftAt(now);
            }
        }
        signals.deleteFor(call.getCallSessionId(), userId);
        CallParticipant mine = new CallParticipant();
        mine.setCallSession(call);
        mine.setUser(me);
        mine.setJoinedAt(now);
        mine = participants.save(mine);

        User other = otherPerson(a, userId);
        Optional<CallParticipant> otherIn = inCall(call, other.getUserId());
        if (otherIn.isPresent()) {
            call.setStatus(CallStatus.Active);
            if (call.getStartedAt() == null) {
                call.setStartedAt(now);
            }
        } else {
            call.setStatus(CallStatus.Initiated);
        }
        call.setEndedAt(null);

        return new JoinDto(call.getCallSessionId(), roleOf(a, userId), other.getDisplayName(), otherIn.isPresent(),
                otherIn.map(CallParticipant::getParticipantId).orElse(null), mine.getParticipantId(),
                iceServers, a.getScheduledTime(), a.getEndTime());
    }

    /** New signals for me (after the last one I saw), and whether the other person is in the call. */
    @Transactional(readOnly = true)
    public StateDto state(Integer userId, Integer callId, Integer afterSignalId) {
        CallSession call = requireCall(userId, callId);
        Appointment a = call.getAppointment();
        Optional<CallParticipant> otherIn = inCall(call, otherPerson(a, userId).getUserId());
        List<SignalDto> mine = signals.findNewFor(call.getCallSessionId(), userId,
                afterSignalId == null ? 0 : afterSignalId, now()).stream()
                .map(s -> new SignalDto(s.getSignalId(), s.getSignalType().name(), s.getPayload()))
                .toList();
        return new StateDto(call.getStatus().name(), inCall(call, userId).isPresent(), otherIn.isPresent(),
                otherIn.map(CallParticipant::getParticipantId).orElse(null), mine);
    }

    /** Pass a WebRTC signal to the other person. */
    public void signal(Integer userId, Integer callId, String type, String payload) {
        CallSession call = requireCall(userId, callId);
        SignalType signalType;
        try {
            signalType = SignalType.valueOf(type == null ? "" : type);
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Unknown signal type.");
        }
        String body = payload == null ? "" : payload;
        if (body.length() > MAX_PAYLOAD_LENGTH) {
            throw ApiException.badRequest("Signal is too large.");
        }
        if (!rateLimiter.tryAcquire("call-signal:" + userId, MAX_SIGNALS_PER_MINUTE, Duration.ofMinutes(1))) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many call messages. Please rejoin the call.");
        }
        if (inCall(call, userId).isEmpty()) {
            throw ApiException.conflict("You're not in this call any more. Please join again.");
        }
        send(call, userId, otherPerson(call.getAppointment(), userId).getUserId(), signalType, body);
    }

    /** Leave the call. The other person is told straight away (a Hangup signal). */
    public void leave(Integer userId, Integer callId) {
        CallSession call = requireCall(userId, callId);
        LocalDateTime now = now();
        boolean wasIn = false;
        for (CallParticipant p : participants.findInCall(call.getCallSessionId())) {
            if (p.getUser().getUserId().equals(userId)) {
                p.setLeftAt(now);
                wasIn = true;
            }
        }
        if (!wasIn) {
            return;
        }
        Integer otherId = otherPerson(call.getAppointment(), userId).getUserId();
        if (inCall(call, otherId).isPresent()) {
            call.setStatus(CallStatus.Initiated); // the other person is waiting on their own
            send(call, userId, otherId, SignalType.Hangup, "{}");
        } else {
            endCall(call, now);
        }
    }

    /**
     * Every 5 minutes: delete expired signals, and close calls whose join window is over
     * (for example when someone closed their laptop without leaving).
     */
    @Scheduled(fixedDelay = 5, initialDelay = 1, timeUnit = TimeUnit.MINUTES)
    public void cleanUp() {
        LocalDateTime now = now();
        int deleted = signals.deleteExpired(now);
        int closed = 0;
        for (CallSession call : calls.findWithStatus(List.of(CallStatus.Initiated, CallStatus.Active))) {
            if (now.isAfter(call.getAppointment().getEndTime().plusMinutes(JOIN_LATE_MINUTES))) {
                participants.findInCall(call.getCallSessionId()).forEach(p -> p.setLeftAt(now));
                endCall(call, now);
                closed++;
            }
        }
        if (deleted > 0 || closed > 0) {
            log.info("Call clean-up: {} old signals deleted, {} calls closed", deleted, closed);
        }
    }

    // ---------- helpers ----------

    private void endCall(CallSession call, LocalDateTime now) {
        call.setStatus(call.getStartedAt() != null ? CallStatus.Ended : CallStatus.Missed);
        call.setEndedAt(now);
    }

    private void send(CallSession call, Integer from, Integer to, SignalType type, String payload) {
        LocalDateTime now = now();
        CallSignal s = new CallSignal();
        s.setCallSession(call);
        s.setSenderUserId(from);
        s.setRecipientUserId(to);
        s.setSignalType(type);
        s.setPayload(payload);
        s.setCreatedAt(now);
        s.setExpiresAt(now.plus(SIGNAL_LIFETIME));
        signals.save(s);
    }

    /** The call, if this user is the patient or therapist of its appointment; otherwise "not found". */
    private CallSession requireCall(Integer userId, Integer callId) {
        return calls.findById(callId == null ? -1 : callId)
                .filter(c -> isPartOf(c.getAppointment(), userId))
                .orElseThrow(() -> ApiException.notFound("Call not found."));
    }

    /** This user's current connection to the call, if they're in it. */
    private Optional<CallParticipant> inCall(CallSession call, Integer userId) {
        return participants.findInCall(call.getCallSessionId()).stream()
                .filter(p -> p.getUser().getUserId().equals(userId))
                .findFirst();
    }

    private static boolean isPartOf(Appointment a, Integer userId) {
        return userId != null && (a.getClient().getUserId().equals(userId) || a.getTherapist().getUserId().equals(userId));
    }

    private static User otherPerson(Appointment a, Integer userId) {
        return a.getTherapist().getUserId().equals(userId) ? a.getClient() : a.getTherapist();
    }

    private static String roleOf(Appointment a, Integer userId) {
        return a.getTherapist().getUserId().equals(userId) ? "therapist" : "patient";
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private LocalDateTime now() {
        return LocalDateTime.now(zone).withNano(0);
    }
}
