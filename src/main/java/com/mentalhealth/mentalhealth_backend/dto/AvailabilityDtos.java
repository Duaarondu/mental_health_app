package com.mentalhealth.mentalhealth_backend.dto;

import java.time.LocalDate;
import java.util.List;

/** Request and response bodies for therapists' available hours and open booking times. */
public final class AvailabilityDtos {

    private AvailabilityDtos() {
    }

    /** "09:00" to "17:00" (24-hour clock, on the quarter hour). */
    public record RangeDto(String start, String end) {
    }

    /** day = "MONDAY" ... "SUNDAY". No ranges = day off. */
    public record DayHoursDto(String day, List<RangeDto> ranges) {
    }

    /** usingDefault = the therapist hasn't set their own hours yet. */
    public record HoursDto(List<DayHoursDto> days, boolean usingDefault, String timeZone) {
    }

    public record UpdateHoursRequest(List<DayHoursDto> days) {
    }

    /** Start times ("09:00", "09:15", ...) still open on one date. */
    public record OpenDayDto(LocalDate date, List<String> times) {
    }

    public record OpenSlotsDto(Integer therapistId, int duration, String timeZone, List<OpenDayDto> days) {
    }
}
