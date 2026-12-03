package com.mentalhealth.mentalhealth_backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.mentalhealth.mentalhealth_backend.dto.AuthRequests.RegisterRequest;
import com.mentalhealth.mentalhealth_backend.dto.AvailabilityDtos.DayHoursDto;
import com.mentalhealth.mentalhealth_backend.dto.AvailabilityDtos.HoursDto;
import com.mentalhealth.mentalhealth_backend.dto.AvailabilityDtos.OpenDayDto;
import com.mentalhealth.mentalhealth_backend.dto.AvailabilityDtos.OpenSlotsDto;
import com.mentalhealth.mentalhealth_backend.dto.AvailabilityDtos.RangeDto;
import com.mentalhealth.mentalhealth_backend.model.User;
import com.mentalhealth.mentalhealth_backend.repository.UserRepository;
import com.mentalhealth.mentalhealth_backend.service.ApiException;
import com.mentalhealth.mentalhealth_backend.service.AppointmentService;
import com.mentalhealth.mentalhealth_backend.service.AuthService;
import com.mentalhealth.mentalhealth_backend.service.AvailabilityService;
import com.mentalhealth.mentalhealth_backend.service.WeeklyHours;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AvailabilityServiceTests {

    @Autowired AvailabilityService availabilityService;
    @Autowired AppointmentService appointmentService;
    @Autowired AuthService authService;
    @Autowired UserRepository userRepository;
    @Value("${app.time-zone:America/New_York}") String timeZone;

    User patient;
    User therapist;

    @BeforeEach
    void setUp() {
        patient = authService.register(new RegisterRequest("hourspatient", "password123", "Hou", "Rs", "patient", null));
        therapist = authService.register(new RegisterRequest("hourstherapist", "password123", "Ava", "Lable", "therapist", ""));
        therapist.setIsVerified(true);
        userRepository.save(therapist);
    }

    /** Monday-Sunday with the same hours each day. */
    private static List<DayHoursDto> everyDay(String start, String end) {
        List<DayHoursDto> days = new ArrayList<>();
        for (DayOfWeek d : DayOfWeek.values()) {
            days.add(new DayHoursDto(d.name(), List.of(new RangeDto(start, end))));
        }
        return days;
    }

    /** Next week, same weekday as today, at this time. */
    private LocalDateTime nextWeekAt(int hour, int minute) {
        return LocalDate.now(ZoneId.of(timeZone)).plusDays(7).atTime(hour, minute);
    }

    @Test
    void newTherapistsUseTheDefaultHoursUntilTheySetTheirOwn() {
        HoursDto h = availabilityService.myHours(therapist.getUserId());
        assertTrue(h.usingDefault());
        assertEquals(7, h.days().size());
        assertEquals("09:00", h.days().get(0).ranges().get(0).start());
        assertEquals("21:00", h.days().get(0).ranges().get(0).end());
    }

    @Test
    void savedHoursAreKeptAndUsedForBooking() {
        availabilityService.updateMyHours(therapist.getUserId(), everyDay("10:00", "12:00"));
        HoursDto h = availabilityService.myHours(therapist.getUserId());
        assertFalse(h.usingDefault());
        assertEquals("10:00", h.days().get(2).ranges().get(0).start());

        assertThrows(ApiException.class, () ->
                appointmentService.book(patient.getUserId(), therapist.getUserId(), nextWeekAt(15, 0), 50));
        assertThrows(ApiException.class, () -> // would end at 12:20, after the hours
                appointmentService.book(patient.getUserId(), therapist.getUserId(), nextWeekAt(11, 30), 50));
        appointmentService.book(patient.getUserId(), therapist.getUserId(), nextWeekAt(11, 0), 50);
    }

    @Test
    void daysOffCantBeBooked() {
        List<DayHoursDto> days = new ArrayList<>(everyDay("09:00", "17:00"));
        DayOfWeek off = nextWeekAt(10, 0).getDayOfWeek();
        days.removeIf(d -> d.day().equals(off.name()));
        availabilityService.updateMyHours(therapist.getUserId(), days);
        assertThrows(ApiException.class, () ->
                appointmentService.book(patient.getUserId(), therapist.getUserId(), nextWeekAt(10, 0), 30));
    }

    @Test
    void sessionsStartOnTheQuarterHour() {
        assertThrows(ApiException.class, () ->
                appointmentService.book(patient.getUserId(), therapist.getUserId(), nextWeekAt(10, 13), 30));
    }

    @Test
    void badHoursAreRefused() {
        assertThrows(ApiException.class, () ->
                availabilityService.updateMyHours(therapist.getUserId(), everyDay("17:00", "09:00")));
        assertThrows(ApiException.class, () ->
                availabilityService.updateMyHours(therapist.getUserId(), everyDay("09:10", "17:00")));
        assertThrows(ApiException.class, () ->
                availabilityService.updateMyHours(therapist.getUserId(), everyDay("9am", "5pm")));
        assertThrows(ApiException.class, () -> availabilityService.updateMyHours(therapist.getUserId(),
                List.of(new DayHoursDto("MONDAY", List.of(new RangeDto("09:00", "12:00"), new RangeDto("11:00", "14:00"))))));
        assertThrows(ApiException.class, () ->
                availabilityService.updateMyHours(patient.getUserId(), everyDay("09:00", "17:00")));
    }

    @Test
    void openTimesSkipBookedSessionsAndThePast() {
        availabilityService.updateMyHours(therapist.getUserId(), everyDay("09:00", "12:00"));
        appointmentService.book(patient.getUserId(), therapist.getUserId(), nextWeekAt(10, 0), 50);

        OpenSlotsDto slots = availabilityService.openSlots(therapist.getUserId(), null, 50);
        LocalDate day = nextWeekAt(10, 0).toLocalDate();
        OpenDayDto open = slots.days().stream().filter(d -> d.date().equals(day)).findFirst().orElseThrow();
        assertTrue(open.times().contains("09:00"));
        assertFalse(open.times().contains("09:15"), "would overlap the 10:00 session");
        assertFalse(open.times().contains("10:00"));
        assertTrue(open.times().contains("11:00"));
        assertFalse(open.times().contains("11:15"), "would end after 12:00");

        LocalDateTime now = LocalDateTime.now(ZoneId.of(timeZone));
        for (OpenDayDto d : slots.days()) {
            for (String t : d.times()) {
                assertTrue(d.date().atTime(LocalTime.parse(t)).isAfter(now));
            }
        }
    }

    @Test
    void weeklyHoursSurviveBeingSavedAsText() {
        WeeklyHours h = WeeklyHours.fromText("MONDAY=09:00-12:00,13:00-17:00;FRIDAY=10:00-14:00");
        assertEquals(2, h.on(DayOfWeek.MONDAY).size());
        assertTrue(h.on(DayOfWeek.TUESDAY).isEmpty());
        assertEquals(h.toText(), WeeklyHours.fromText(h.toText()).toText());
        assertTrue(WeeklyHours.fromText(WeeklyHours.NO_HOURS).isEmpty());
        assertFalse(WeeklyHours.fromText("not a schedule").isEmpty(), "unreadable text falls back to the default");
    }
}
