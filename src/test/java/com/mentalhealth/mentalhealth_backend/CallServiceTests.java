package com.mentalhealth.mentalhealth_backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.mentalhealth.mentalhealth_backend.dto.AuthRequests.RegisterRequest;
import com.mentalhealth.mentalhealth_backend.dto.CallDtos.JoinDto;
import com.mentalhealth.mentalhealth_backend.dto.CallDtos.StateDto;
import com.mentalhealth.mentalhealth_backend.model.Appointment;
import com.mentalhealth.mentalhealth_backend.model.AppointmentStatus;
import com.mentalhealth.mentalhealth_backend.model.User;
import com.mentalhealth.mentalhealth_backend.repository.AppointmentRepository;
import com.mentalhealth.mentalhealth_backend.repository.UserRepository;
import com.mentalhealth.mentalhealth_backend.service.ApiException;
import com.mentalhealth.mentalhealth_backend.service.AuthService;
import com.mentalhealth.mentalhealth_backend.service.CallService;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CallServiceTests {

    @Autowired CallService callService;
    @Autowired AuthService authService;
    @Autowired UserRepository userRepository;
    @Autowired AppointmentRepository appointmentRepository;
    @Value("${app.time-zone:America/New_York}") String timeZone;

    User patient;
    User otherPatient;
    User therapist;
    Appointment current;

    @BeforeEach
    void setUp() {
        patient = authService.register(new RegisterRequest("callpatient", "password123", "Cal", "Patient", "patient", null));
        otherPatient = authService.register(new RegisterRequest("callother", "password123", "Oth", "Er", "patient", null));
        therapist = authService.register(new RegisterRequest("calltherapist", "password123", "Cal", "Lerapist", "therapist", ""));
        therapist.setIsVerified(true);
        userRepository.save(therapist);
        current = appointment(clock().minusMinutes(5)); // started 5 minutes ago
    }

    private LocalDateTime clock() {
        return LocalDateTime.now(ZoneId.of(timeZone)).withSecond(0).withNano(0);
    }

    private Appointment appointment(LocalDateTime start) {
        Appointment a = new Appointment();
        a.setClient(patient);
        a.setTherapist(therapist);
        a.setScheduledTime(start);
        a.setDuration(50);
        a.setStatus(AppointmentStatus.Scheduled);
        return appointmentRepository.save(a);
    }

    @Test
    void onlyThePatientAndTherapistCanJoin() {
        ApiException e = assertThrows(ApiException.class, () -> callService.join(otherPatient.getUserId(), current.getAppointmentId()));
        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
        JoinDto j = callService.join(patient.getUserId(), current.getAppointmentId());
        assertThrows(ApiException.class, () -> callService.state(otherPatient.getUserId(), j.callId(), 0));
        assertThrows(ApiException.class, () -> callService.signal(otherPatient.getUserId(), j.callId(), "Offer", "x"));
    }

    @Test
    void youCanJoinFromTenMinutesBeforeTheStart() {
        Appointment later = appointment(clock().plusHours(2));
        assertThrows(ApiException.class, () -> callService.join(patient.getUserId(), later.getAppointmentId()));
        Appointment soon = appointment(clock().plusMinutes(5));
        callService.join(patient.getUserId(), soon.getAppointmentId());
    }

    @Test
    void cancelledAndFinishedSessionsCantBeJoined() {
        Appointment cancelled = appointment(clock());
        cancelled.setStatus(AppointmentStatus.Cancelled);
        assertThrows(ApiException.class, () -> callService.join(patient.getUserId(), cancelled.getAppointmentId()));
        Appointment longAgo = appointment(clock().minusHours(3));
        assertThrows(ApiException.class, () -> callService.join(patient.getUserId(), longAgo.getAppointmentId()));
    }

    @Test
    void theCallIsActiveOnceBothPeopleJoin() {
        JoinDto p = callService.join(patient.getUserId(), current.getAppointmentId());
        assertEquals("patient", p.role());
        assertFalse(p.otherInCall());
        assertEquals("Initiated", callService.state(patient.getUserId(), p.callId(), 0).status());

        JoinDto t = callService.join(therapist.getUserId(), current.getAppointmentId());
        assertEquals("therapist", t.role());
        assertEquals(p.callId(), t.callId(), "one call per session");
        assertTrue(t.otherInCall());
        assertEquals(p.myConnectionId(), t.otherConnectionId());

        StateDto s = callService.state(patient.getUserId(), p.callId(), 0);
        assertEquals("Active", s.status());
        assertTrue(s.otherInCall());
        assertEquals(t.myConnectionId(), s.otherConnectionId());
        assertFalse(p.iceServers().isEmpty(), "STUN server for the browsers");
    }

    @Test
    void signalsOnlyReachTheOtherPersonAndOnlyOnce() {
        JoinDto p = callService.join(patient.getUserId(), current.getAppointmentId());
        callService.join(therapist.getUserId(), current.getAppointmentId());
        callService.signal(therapist.getUserId(), p.callId(), "Offer", "{\"sdp\":\"v=0\"}");

        StateDto forPatient = callService.state(patient.getUserId(), p.callId(), 0);
        assertEquals(1, forPatient.signals().size());
        assertEquals("Offer", forPatient.signals().get(0).type());
        assertEquals("{\"sdp\":\"v=0\"}", forPatient.signals().get(0).payload());
        assertTrue(callService.state(therapist.getUserId(), p.callId(), 0).signals().isEmpty());
        // Asking again "after" the last one seen gives nothing new
        assertTrue(callService.state(patient.getUserId(), p.callId(), forPatient.signals().get(0).id()).signals().isEmpty());
    }

    @Test
    void badSignalsAreRefused() {
        JoinDto p = callService.join(patient.getUserId(), current.getAppointmentId());
        assertThrows(ApiException.class, () -> callService.signal(patient.getUserId(), p.callId(), "Explode", "{}"));
        String huge = "x".repeat(CallService.MAX_PAYLOAD_LENGTH + 1);
        assertThrows(ApiException.class, () -> callService.signal(patient.getUserId(), p.callId(), "Answer", huge));
        // The therapist hasn't joined: they can't send signals yet
        ApiException e = assertThrows(ApiException.class, () -> callService.signal(therapist.getUserId(), p.callId(), "Offer", "{}"));
        assertEquals(HttpStatus.CONFLICT, e.getStatus());
    }

    @Test
    void leavingTellsTheOtherPersonAndEndsTheCall() {
        JoinDto p = callService.join(patient.getUserId(), current.getAppointmentId());
        callService.join(therapist.getUserId(), current.getAppointmentId());

        callService.leave(patient.getUserId(), p.callId());
        StateDto forTherapist = callService.state(therapist.getUserId(), p.callId(), 0);
        assertFalse(forTherapist.otherInCall());
        assertEquals("Hangup", forTherapist.signals().get(forTherapist.signals().size() - 1).type());

        callService.leave(therapist.getUserId(), p.callId());
        assertEquals("Ended", callService.state(therapist.getUserId(), p.callId(), 0).status());
    }

    @Test
    void aCallOnlyOnePersonCameToIsMissed() {
        JoinDto p = callService.join(patient.getUserId(), current.getAppointmentId());
        callService.leave(patient.getUserId(), p.callId());
        assertEquals("Missed", callService.state(patient.getUserId(), p.callId(), 0).status());
    }

    @Test
    void rejoiningReplacesTheOldConnection() {
        callService.join(patient.getUserId(), current.getAppointmentId());
        JoinDto again = callService.join(patient.getUserId(), current.getAppointmentId());
        JoinDto t = callService.join(therapist.getUserId(), current.getAppointmentId());
        assertEquals(again.myConnectionId(), t.otherConnectionId());
    }

    @Test
    void rejoiningThrowsAwaySignalsMeantForTheOldConnection() {
        JoinDto p = callService.join(patient.getUserId(), current.getAppointmentId());
        callService.join(therapist.getUserId(), current.getAppointmentId());
        callService.signal(therapist.getUserId(), p.callId(), "Offer", "{}");
        callService.join(patient.getUserId(), current.getAppointmentId()); // e.g. after a page reload
        assertTrue(callService.state(patient.getUserId(), p.callId(), 0).signals().isEmpty());
    }

    @Test
    void cleanUpClosesCallsAfterTheSession() {
        JoinDto p = callService.join(patient.getUserId(), current.getAppointmentId());
        current.setScheduledTime(clock().minusHours(3)); // pretend the session was long ago
        callService.cleanUp();
        StateDto s = callService.state(patient.getUserId(), p.callId(), 0);
        assertEquals("Missed", s.status());
        assertFalse(s.meInCall());
    }
}
