package com.mentalhealth.mentalhealth_backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.mentalhealth.mentalhealth_backend.dto.AuthRequests.RegisterRequest;
import com.mentalhealth.mentalhealth_backend.dto.MessageDtos.MessageDto;
import com.mentalhealth.mentalhealth_backend.dto.MessageDtos.ThreadDto;
import com.mentalhealth.mentalhealth_backend.dto.MessageDtos.ThreadSummaryDto;
import com.mentalhealth.mentalhealth_backend.model.Appointment;
import com.mentalhealth.mentalhealth_backend.model.User;
import com.mentalhealth.mentalhealth_backend.repository.FollowUpMessageRepository;
import com.mentalhealth.mentalhealth_backend.repository.UserRepository;
import com.mentalhealth.mentalhealth_backend.service.ApiException;
import com.mentalhealth.mentalhealth_backend.service.AppointmentService;
import com.mentalhealth.mentalhealth_backend.service.AuthService;
import com.mentalhealth.mentalhealth_backend.service.MessageService;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MessageServiceTests {

    @Autowired AuthService authService;
    @Autowired AppointmentService appointmentService;
    @Autowired MessageService messageService;
    @Autowired FollowUpMessageRepository messageRepository;
    @Autowired UserRepository userRepository;

    User patient;
    User otherPatient;
    User therapist;
    User otherTherapist;
    Appointment booking;

    @BeforeEach
    void setUp() {
        patient = authService.register(new RegisterRequest("patient1", "password123", "Pat", "One", "patient", null));
        otherPatient = authService.register(new RegisterRequest("patient2", "password123", "Pat", "Two", "patient", null));
        therapist = verifiedTherapist("therapist1");
        otherTherapist = verifiedTherapist("therapist2");
        LocalDateTime nextWeek = LocalDateTime.now().plusDays(7).withHour(15).withMinute(0).withSecond(0).withNano(0);
        booking = appointmentService.book(patient.getUserId(), therapist.getUserId(), nextWeek, 50);
    }

    private User verifiedTherapist(String username) {
        User t = authService.register(new RegisterRequest(username, "password123", "Terry", "Ther", "therapist", "Anxiety"));
        t.setIsVerified(true);
        return userRepository.save(t);
    }

    @Test
    void therapistFollowsUpAndThePatientCanReply() {
        messageService.send(therapist.getUserId(), patient.getUserId(), "How are you doing right now?");
        MessageDto reply = messageService.send(patient.getUserId(), therapist.getUserId(), "A bit better, thanks.");
        assertTrue(reply.fromMe());

        ThreadDto forPatient = messageService.thread(patient.getUserId(), therapist.getUserId());
        assertEquals(2, forPatient.messages().size());
        assertEquals("How are you doing right now?", forPatient.messages().get(0).content());
        assertFalse(forPatient.messages().get(0).fromMe());
        assertTrue(forPatient.canReply());
    }

    @Test
    void messagesAreEncryptedInTheDatabase() {
        MessageDto sent = messageService.send(therapist.getUserId(), patient.getUserId(), "Checking in after your alert");
        String stored = messageRepository.findById(sent.id()).orElseThrow().getEncryptedContent();
        assertTrue(stored.startsWith("v1:"));
        assertFalse(stored.contains("Checking in"));
    }

    @Test
    void patientsCannotStartAConversation() {
        assertThrows(ApiException.class, () -> messageService.send(patient.getUserId(), therapist.getUserId(), "Hi"));
        assertThrows(ApiException.class, () -> messageService.thread(patient.getUserId(), therapist.getUserId()));
    }

    @Test
    void therapistsCanOnlyMessageTheirOwnClients() {
        assertThrows(ApiException.class, () -> messageService.send(therapist.getUserId(), otherPatient.getUserId(), "Hi"));
        assertThrows(ApiException.class, () -> messageService.send(otherTherapist.getUserId(), patient.getUserId(), "Hi"));
        // Patient to patient and therapist to therapist make no sense
        assertThrows(ApiException.class, () -> messageService.send(patient.getUserId(), otherPatient.getUserId(), "Hi"));
        assertThrows(ApiException.class, () -> messageService.thread(therapist.getUserId(), otherTherapist.getUserId()));
    }

    @Test
    void nobodyElseCanReadTheConversation() {
        messageService.send(therapist.getUserId(), patient.getUserId(), "Private follow-up");
        assertThrows(ApiException.class, () -> messageService.thread(otherTherapist.getUserId(), patient.getUserId()));
        assertTrue(messageService.threadsFor(otherPatient.getUserId()).isEmpty());
        assertTrue(messageService.threadsFor(otherTherapist.getUserId()).isEmpty());
    }

    @Test
    void cancellingTheBookingClosesTheConversationButKeepsItReadable() {
        messageService.send(therapist.getUserId(), patient.getUserId(), "Before cancelling");
        appointmentService.cancel(patient.getUserId(), booking.getAppointmentId());

        ThreadDto thread = messageService.thread(patient.getUserId(), therapist.getUserId());
        assertEquals(1, thread.messages().size());
        assertFalse(thread.canReply());
        assertThrows(ApiException.class, () -> messageService.send(patient.getUserId(), therapist.getUserId(), "Hi"));
        assertThrows(ApiException.class, () -> messageService.send(therapist.getUserId(), patient.getUserId(), "Hi"));
    }

    @Test
    void unreadCountsClearWhenTheConversationIsOpened() {
        messageService.send(therapist.getUserId(), patient.getUserId(), "First");
        messageService.send(therapist.getUserId(), patient.getUserId(), "Second");

        List<ThreadSummaryDto> before = messageService.threadsFor(patient.getUserId());
        assertEquals(1, before.size());
        assertEquals(2, before.get(0).unread());
        assertEquals("Second", before.get(0).lastMessage());
        assertEquals(0, messageService.threadsFor(therapist.getUserId()).get(0).unread());

        messageService.thread(patient.getUserId(), therapist.getUserId());
        assertEquals(0, messageService.threadsFor(patient.getUserId()).get(0).unread());
    }

    @Test
    void emptyAndOverlongMessagesAreRejected() {
        assertThrows(ApiException.class, () -> messageService.send(therapist.getUserId(), patient.getUserId(), "   "));
        assertThrows(ApiException.class, () -> messageService.send(therapist.getUserId(), patient.getUserId(), null));
        String tooLong = "a".repeat(MessageService.MAX_LENGTH + 1);
        assertThrows(ApiException.class, () -> messageService.send(therapist.getUserId(), patient.getUserId(), tooLong));
    }

    @Test
    void anonymousPatientsCanReceiveAndReply() {
        User anon = authService.createAnonymous("Quiet Fox").user();
        LocalDateTime later = LocalDateTime.now().plusDays(8).withHour(10).withMinute(0).withSecond(0).withNano(0);
        appointmentService.book(anon.getUserId(), therapist.getUserId(), later, 30);

        messageService.send(therapist.getUserId(), anon.getUserId(), "Checking in");
        messageService.send(anon.getUserId(), therapist.getUserId(), "Thanks");

        ThreadSummaryDto summary = messageService.threadsFor(therapist.getUserId()).stream()
                .filter(t -> t.otherUserId().equals(anon.getUserId())).findFirst().orElseThrow();
        assertEquals("Quiet Fox (anonymous)", summary.otherName());
        assertEquals(1, summary.unread());
    }
}
