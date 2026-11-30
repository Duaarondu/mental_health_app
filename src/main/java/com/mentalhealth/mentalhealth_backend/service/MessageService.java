package com.mentalhealth.mentalhealth_backend.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mentalhealth.mentalhealth_backend.dto.MessageDtos.MessageDto;
import com.mentalhealth.mentalhealth_backend.dto.MessageDtos.ThreadDto;
import com.mentalhealth.mentalhealth_backend.dto.MessageDtos.ThreadSummaryDto;
import com.mentalhealth.mentalhealth_backend.model.AppointmentStatus;
import com.mentalhealth.mentalhealth_backend.model.FollowUpMessage;
import com.mentalhealth.mentalhealth_backend.model.User;
import com.mentalhealth.mentalhealth_backend.repository.AppointmentRepository;
import com.mentalhealth.mentalhealth_backend.repository.FollowUpMessageRepository;
import com.mentalhealth.mentalhealth_backend.repository.UserRepository;
import com.mentalhealth.mentalhealth_backend.security.RateLimiter;

/**
 * Private follow-up messages between a patient and their therapist, e.g. after a crisis alert.
 *
 * Rules:
 * - A conversation is between one patient and one therapist they have a scheduled or completed
 *   (not cancelled) session with.
 * - The therapist always writes first; after that the patient can reply.
 * - Text is encrypted before it's saved, like the journal.
 * - Nobody else can read a conversation. Old conversations stay readable if the booking is cancelled,
 *   but no new messages can be sent.
 */
@Service
@Transactional
public class MessageService {

    public static final int MAX_LENGTH = 2000;
    public static final int MAX_PER_HOUR = 30;
    public static final String UNREADABLE = "(This message can't be opened.)";
    private static final int PREVIEW_LENGTH = 90;

    private static final Logger log = LoggerFactory.getLogger(MessageService.class);

    private final FollowUpMessageRepository messageRepository;
    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final JournalCrypto crypto;
    private final RateLimiter rateLimiter;
    private final ZoneId zone;

    public MessageService(FollowUpMessageRepository messageRepository, UserRepository userRepository,
            AppointmentRepository appointmentRepository, JournalCrypto crypto, RateLimiter rateLimiter,
            @Value("${app.time-zone:America/New_York}") String timeZone) {
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.appointmentRepository = appointmentRepository;
        this.crypto = crypto;
        this.rateLimiter = rateLimiter;
        this.zone = ZoneId.of(timeZone);
    }

    /** My conversations, most recent first. */
    @Transactional(readOnly = true)
    public List<ThreadSummaryDto> threadsFor(Integer meId) {
        User me = load(meId);
        Map<Integer, List<FollowUpMessage>> byOther = new LinkedHashMap<>();
        for (FollowUpMessage m : messageRepository.findAllFor(meId)) {
            User other = me.isTherapist() ? m.getClient() : m.getTherapist();
            // Only conversations where I'm on the right side (a therapist can't also be a client here)
            if ((me.isTherapist() && !m.getTherapist().getUserId().equals(meId))
                    || (!me.isTherapist() && !m.getClient().getUserId().equals(meId))) {
                continue;
            }
            byOther.computeIfAbsent(other.getUserId(), k -> new ArrayList<>()).add(m);
        }
        List<ThreadSummaryDto> result = new ArrayList<>();
        for (List<FollowUpMessage> msgs : byOther.values()) {
            FollowUpMessage last = msgs.get(0); // newest first
            User other = me.isTherapist() ? last.getClient() : last.getTherapist();
            int unread = (int) msgs.stream()
                    .filter(m -> !m.getSender().getUserId().equals(meId) && m.getReadAt() == null)
                    .count();
            result.add(new ThreadSummaryDto(other.getUserId(), other.getDisplayName(),
                    preview(decrypt(last)), last.getSender().getUserId().equals(meId), last.getSentAt(), unread));
        }
        return result;
    }

    /** One conversation, oldest first. Opening it marks the other person's messages as read. */
    public ThreadDto thread(Integer meId, Integer otherId) {
        Pair pair = pairFor(meId, otherId);
        List<FollowUpMessage> msgs = messageRepository.findThread(pair.client().getUserId(), pair.therapist().getUserId());
        boolean active = hasActiveBooking(pair);

        if (msgs.isEmpty() && !(pair.meIsTherapist() && active)) {
            // Patients can't start conversations; therapists only with their own clients
            throw ApiException.notFound("Conversation not found.");
        }

        LocalDateTime now = now();
        List<MessageDto> out = new ArrayList<>();
        for (FollowUpMessage m : msgs) {
            boolean fromMe = m.getSender().getUserId().equals(meId);
            if (!fromMe && m.getReadAt() == null) {
                m.setReadAt(now);
            }
            out.add(toDto(m, meId));
        }

        String note = null;
        if (!active) {
            note = "This conversation is closed because there's no active booking between you.";
        }
        return new ThreadDto(pair.other().getUserId(), pair.other().getDisplayName(), active, note, out);
    }

    public MessageDto send(Integer meId, Integer otherId, String content) {
        Pair pair = pairFor(meId, otherId);
        String text = content == null ? "" : content.strip();
        if (text.isEmpty()) {
            throw ApiException.badRequest("Write a message first.");
        }
        if (text.length() > MAX_LENGTH) {
            throw ApiException.badRequest("Messages can be up to " + MAX_LENGTH + " characters.");
        }
        boolean hasHistory = !messageRepository.findThread(pair.client().getUserId(), pair.therapist().getUserId()).isEmpty();
        if (!hasActiveBooking(pair)) {
            // Same answer as for a user who doesn't exist, so ids can't be probed for their role
            throw hasHistory ? ApiException.forbidden("This conversation is closed.")
                    : ApiException.notFound("Conversation not found.");
        }
        if (!pair.meIsTherapist() && !hasHistory) {
            throw ApiException.forbidden("Your therapist will message you here first.");
        }
        if (!rateLimiter.tryAcquire("messages:" + meId, MAX_PER_HOUR, Duration.ofHours(1))) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "You've sent a lot of messages. Please wait a while before sending more.");
        }

        FollowUpMessage m = new FollowUpMessage();
        m.setClient(pair.client());
        m.setTherapist(pair.therapist());
        m.setSender(pair.me());
        m.setEncryptedContent(crypto.encrypt(text));
        m.setSentAt(now());
        return toDto(messageRepository.save(m), meId);
    }

    // ---------- helpers ----------

    private record Pair(User me, User other, User client, User therapist, boolean meIsTherapist) {
    }

    /** Works out who's the patient and who's the therapist, and refuses anything else. */
    private Pair pairFor(Integer meId, Integer otherId) {
        User me = load(meId);
        User other = userRepository.findById(otherId == null ? -1 : otherId)
                .orElseThrow(() -> ApiException.notFound("Conversation not found."));
        if (me.isTherapist() && other.isPatient()) {
            return new Pair(me, other, other, me, true);
        }
        if (me.isPatient() && other.isTherapist()) {
            return new Pair(me, other, me, other, false);
        }
        throw ApiException.notFound("Conversation not found.");
    }

    private boolean hasActiveBooking(Pair pair) {
        return appointmentRepository.existsActiveBetween(pair.client().getUserId(), pair.therapist().getUserId(),
                AppointmentStatus.Cancelled);
    }

    private User load(Integer id) {
        return userRepository.findById(id).orElseThrow(() -> ApiException.forbidden("Please sign in."));
    }

    private MessageDto toDto(FollowUpMessage m, Integer meId) {
        return new MessageDto(m.getMessageId(), m.getSender().getUserId().equals(meId),
                m.getSender().getDisplayName(), decrypt(m), m.getSentAt());
    }

    private String decrypt(FollowUpMessage m) {
        try {
            return crypto.decrypt(m.getEncryptedContent());
        } catch (IllegalStateException e) {
            log.warn("Message {} could not be decrypted", m.getMessageId());
            return UNREADABLE;
        }
    }

    private static String preview(String text) {
        String oneLine = text.replaceAll("\\s+", " ").strip();
        if (oneLine.length() <= PREVIEW_LENGTH) {
            return oneLine;
        }
        int cut = PREVIEW_LENGTH - 1;
        if (Character.isHighSurrogate(oneLine.charAt(cut - 1))) {
            cut--; // don't split an emoji in half
        }
        return oneLine.substring(0, cut) + "\u2026";
    }

    private LocalDateTime now() {
        return LocalDateTime.now(zone).withNano(0);
    }
}
