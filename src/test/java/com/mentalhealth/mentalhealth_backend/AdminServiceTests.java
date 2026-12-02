package com.mentalhealth.mentalhealth_backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.mentalhealth.mentalhealth_backend.controller.AuthController;
import com.mentalhealth.mentalhealth_backend.dto.AdminDtos.LogEntryDto;
import com.mentalhealth.mentalhealth_backend.dto.AdminDtos.SummaryDto;
import com.mentalhealth.mentalhealth_backend.dto.AdminDtos.TherapistDto;
import com.mentalhealth.mentalhealth_backend.dto.AuthRequests.LoginRequest;
import com.mentalhealth.mentalhealth_backend.dto.AuthRequests.RegisterRequest;
import com.mentalhealth.mentalhealth_backend.model.Role;
import com.mentalhealth.mentalhealth_backend.model.TherapistProfile;
import com.mentalhealth.mentalhealth_backend.model.User;
import com.mentalhealth.mentalhealth_backend.repository.TherapistProfileRepository;
import com.mentalhealth.mentalhealth_backend.repository.UserRepository;
import com.mentalhealth.mentalhealth_backend.service.AdminService;
import com.mentalhealth.mentalhealth_backend.service.ApiException;
import com.mentalhealth.mentalhealth_backend.service.AppointmentService;
import com.mentalhealth.mentalhealth_backend.service.AuthService;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AdminServiceTests {

    @Autowired AdminService adminService;
    @Autowired AuthService authService;
    @Autowired AuthController authController;
    @Autowired AppointmentService appointmentService;
    @Autowired UserRepository userRepository;
    @Autowired TherapistProfileRepository therapistProfiles;
    @Autowired PasswordEncoder passwordEncoder;

    User admin;
    User patient;
    User therapist;

    @BeforeEach
    void setUp() {
        admin = new User();
        admin.setUsername("admintest");
        admin.setPasswordHash(passwordEncoder.encode("admin-password-123"));
        admin.setFirstName("Ada");
        admin.setLastName("Min");
        admin.setRole(Role.ADMIN);
        admin.setIsVerified(true);
        admin = userRepository.save(admin);
        patient = authService.register(new RegisterRequest("admpatient", "password123", "Pat", "Ient", "patient", null));
        therapist = authService.register(new RegisterRequest("admtherapist", "password123", "Thea", "Rapist", "therapist", "Anxiety"));
    }

    @AfterEach
    void clearLogin() {
        SecurityContextHolder.clearContext();
    }

    private void login(String username, String password, String accountType) {
        authController.login(new LoginRequest(username, password, accountType),
                new MockHttpServletRequest(), new MockHttpServletResponse());
    }

    private LocalDateTime nextWeek() {
        return LocalDateTime.now().plusDays(7).withHour(15).withMinute(0).withSecond(0).withNano(0);
    }

    @Test
    void onlyAdminsCanUseTheAdminPages() {
        for (User u : List.of(patient, therapist)) {
            ApiException e = assertThrows(ApiException.class, () -> adminService.summary(u.getUserId()));
            assertEquals(HttpStatus.FORBIDDEN, e.getStatus());
            assertThrows(ApiException.class, () -> adminService.users(u.getUserId(), ""));
            assertThrows(ApiException.class, () -> adminService.verifyTherapist(u.getUserId(), therapist.getUserId()));
            assertThrows(ApiException.class, () -> adminService.suspend(u.getUserId(), patient.getUserId(), null));
        }
    }

    @Test
    void verifyingATherapistLetsPatientsBookThemAndIsLogged() {
        assertThrows(ApiException.class, () ->
                appointmentService.book(patient.getUserId(), therapist.getUserId(), nextWeek(), 50));

        TherapistDto t = adminService.verifyTherapist(admin.getUserId(), therapist.getUserId());
        assertTrue(t.verified());
        assertNotNull(t.verifiedAt());
        TherapistProfile profile = therapistProfiles.findById(therapist.getUserId()).orElseThrow();
        assertEquals(admin.getUserId(), profile.getVerifiedBy());

        appointmentService.book(patient.getUserId(), therapist.getUserId(), nextWeek(), 50);

        List<LogEntryDto> log = adminService.activity(admin.getUserId());
        assertEquals("VerifyTherapist", log.get(0).action());
        assertEquals(therapist.getUserId(), log.get(0).targetId());
    }

    @Test
    void therapistsWaitingForVerificationAreListedFirst() {
        User verified = authService.register(new RegisterRequest("admtherapist2", "password123", "Vera", "Fied", "therapist", ""));
        adminService.verifyTherapist(admin.getUserId(), verified.getUserId());
        List<TherapistDto> list = adminService.therapists(admin.getUserId());
        assertFalse(list.get(0).verified());
        assertTrue(list.stream().anyMatch(TherapistDto::verified));
    }

    @Test
    void revokingVerificationIsLoggedWithTheReason() {
        adminService.verifyTherapist(admin.getUserId(), therapist.getUserId());
        TherapistDto t = adminService.revokeVerification(admin.getUserId(), therapist.getUserId(), "License expired");
        assertFalse(t.verified());
        LogEntryDto last = adminService.activity(admin.getUserId()).get(0);
        assertEquals("RevokeVerification", last.action());
        assertTrue(last.details().contains("License expired"));
    }

    @Test
    void suspendedAccountsCannotSignInUntilRestored() {
        User u = authService.register(new RegisterRequest("suspendme", "password123", "Sus", "Pend", "patient", null));
        adminService.suspend(admin.getUserId(), u.getUserId(), "Spam");
        assertThrows(AuthenticationException.class, () -> login("suspendme", "password123", "patient"));

        adminService.restore(admin.getUserId(), u.getUserId());
        login("suspendme", "password123", "patient");

        List<String> actions = adminService.activity(admin.getUserId()).stream().map(LogEntryDto::action).toList();
        assertEquals(List.of("RestoreUser", "SuspendUser"), actions.subList(0, 2));
    }

    @Test
    void suspendedTherapistsCannotBeBooked() {
        adminService.verifyTherapist(admin.getUserId(), therapist.getUserId());
        adminService.suspend(admin.getUserId(), therapist.getUserId(), null);
        assertThrows(ApiException.class, () ->
                appointmentService.book(patient.getUserId(), therapist.getUserId(), nextWeek(), 50));
    }

    @Test
    void adminsCannotSuspendThemselvesOrOtherAdmins() {
        assertThrows(ApiException.class, () -> adminService.suspend(admin.getUserId(), admin.getUserId(), null));
        User other = new User();
        other.setUsername("admintest2");
        other.setPasswordHash(passwordEncoder.encode("admin-password-123"));
        other.setFirstName("Other");
        other.setLastName("Admin");
        other.setRole(Role.ADMIN);
        User saved = userRepository.save(other);
        assertThrows(ApiException.class, () -> adminService.suspend(admin.getUserId(), saved.getUserId(), null));
    }

    @Test
    void adminsSignInWithTheAdminOptionOnly() {
        login("admintest", "admin-password-123", "admin");
        SecurityContextHolder.clearContext();
        assertThrows(ApiException.class, () -> login("admintest", "admin-password-123", "patient"));
        assertThrows(ApiException.class, () -> login("admpatient", "password123", "admin"));
    }

    @Test
    void theReportCountsAccountsWithoutReadingAnythingPrivate() {
        SummaryDto s = adminService.summary(admin.getUserId());
        assertTrue(s.patients() >= 1);
        assertTrue(s.therapistsWaiting() >= 1);
        assertTrue(s.admins() >= 1);
        assertEquals(8, s.newAccountsByWeek().size());
        long recent = s.newAccountsByWeek().stream().mapToLong(w -> w.count()).sum();
        assertTrue(recent >= 3, "new accounts in the last 8 weeks");
    }

    @Test
    void searchFindsAccountsByUsernameOrName() {
        assertTrue(adminService.users(admin.getUserId(), "admpat").stream()
                .anyMatch(r -> r.id().equals(patient.getUserId())));
        assertTrue(adminService.users(admin.getUserId(), "IENT").stream()
                .anyMatch(r -> r.id().equals(patient.getUserId())));
        assertFalse(adminService.users(admin.getUserId(), "").isEmpty());
    }
}
