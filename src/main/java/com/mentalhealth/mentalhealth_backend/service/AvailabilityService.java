package com.mentalhealth.mentalhealth_backend.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mentalhealth.mentalhealth_backend.dto.AvailabilityDtos.DayHoursDto;
import com.mentalhealth.mentalhealth_backend.dto.AvailabilityDtos.HoursDto;
import com.mentalhealth.mentalhealth_backend.dto.AvailabilityDtos.OpenDayDto;
import com.mentalhealth.mentalhealth_backend.dto.AvailabilityDtos.OpenSlotsDto;
import com.mentalhealth.mentalhealth_backend.dto.AvailabilityDtos.RangeDto;
import com.mentalhealth.mentalhealth_backend.model.Appointment;
import com.mentalhealth.mentalhealth_backend.model.AppointmentStatus;
import com.mentalhealth.mentalhealth_backend.model.TherapistProfile;
import com.mentalhealth.mentalhealth_backend.model.User;
import com.mentalhealth.mentalhealth_backend.repository.AppointmentRepository;
import com.mentalhealth.mentalhealth_backend.repository.TherapistProfileRepository;
import com.mentalhealth.mentalhealth_backend.repository.UserRepository;
import com.mentalhealth.mentalhealth_backend.service.WeeklyHours.TimeRange;

/**
 * Therapists' weekly available hours, and the open times patients can book.
 *
 * Hours are kept in THERAPIST_PROFILE.availabilitySchedule (see WeeklyHours). Sessions start on the
 * quarter hour and must fit inside one block of hours; times already booked with the therapist (or
 * by the patient) aren't offered. All times are in the app's time zone (app.time-zone).
 */
@Service
@Transactional
public class AvailabilityService {

    public static final int SLOT_MINUTES = 15;
    /** How many days ahead the booking form shows open times for. */
    public static final int DAYS_SHOWN = 14;
    static final int MAX_BLOCKS_PER_DAY = 3;
    static final int MIN_BLOCK_MINUTES = 30;

    private final TherapistProfileRepository profiles;
    private final UserRepository users;
    private final AppointmentRepository appointments;
    private final ZoneId zone;

    public AvailabilityService(TherapistProfileRepository profiles, UserRepository users,
            AppointmentRepository appointments, @Value("${app.time-zone:America/New_York}") String timeZone) {
        this.profiles = profiles;
        this.users = users;
        this.appointments = appointments;
        this.zone = ZoneId.of(timeZone);
    }

    /** A therapist's hours (the default hours if they haven't set any). */
    @Transactional(readOnly = true)
    public WeeklyHours hoursFor(Integer therapistId) {
        return WeeklyHours.fromText(profiles.findById(therapistId)
                .map(TherapistProfile::getAvailabilitySchedule).orElse(null));
    }

    @Transactional(readOnly = true)
    public HoursDto myHours(Integer therapistId) {
        requireTherapist(therapistId);
        String saved = profiles.findById(therapistId).map(TherapistProfile::getAvailabilitySchedule).orElse(null);
        return toDto(WeeklyHours.fromText(saved), saved == null || saved.isBlank());
    }

    /** Save new hours. Sessions already booked are kept, even if they're now outside the hours. */
    public HoursDto updateMyHours(Integer therapistId, List<DayHoursDto> days) {
        User t = requireTherapist(therapistId);
        WeeklyHours hours = validate(days);
        TherapistProfile profile = profiles.findById(t.getUserId())
                .orElseGet(() -> profiles.save(new TherapistProfile(t.getUserId(), "")));
        profile.setAvailabilitySchedule(hours.toText());
        profiles.save(profile);
        return toDto(hours, false);
    }

    /** Is this a time a patient may book? (Quarter hour, inside the therapist's hours.) */
    @Transactional(readOnly = true)
    public boolean isWithinHours(Integer therapistId, LocalDateTime start, int minutes) {
        return start.getMinute() % SLOT_MINUTES == 0 && start.getSecond() == 0 && start.getNano() == 0
                && hoursFor(therapistId).fits(start, minutes);
    }

    /**
     * Open start times for the next DAYS_SHOWN days: inside the therapist's hours, in the future,
     * and not overlapping a session already booked with the therapist or by this patient.
     */
    @Transactional(readOnly = true)
    public OpenSlotsDto openSlots(Integer therapistId, Integer patientId, Integer duration) {
        if (duration == null || !AppointmentService.ALLOWED_DURATIONS.contains(duration)) {
            throw ApiException.badRequest("Sessions are 30 or 50 minutes long.");
        }
        users.findById(therapistId == null ? -1 : therapistId)
                .filter(User::isTherapist)
                .filter(u -> Boolean.TRUE.equals(u.getIsVerified()))
                .filter(User::isActiveAccount)
                .orElseThrow(() -> ApiException.notFound("That therapist isn't available for booking."));

        WeeklyHours hours = hoursFor(therapistId);
        LocalDateTime now = LocalDateTime.now(zone);
        List<Appointment> busy = new ArrayList<>(
                appointments.findForTherapistWithStatus(therapistId, AppointmentStatus.Scheduled));
        if (patientId != null) {
            busy.addAll(appointments.findForClientWithStatus(patientId, AppointmentStatus.Scheduled));
        }

        List<OpenDayDto> days = new ArrayList<>();
        LocalDate today = now.toLocalDate();
        for (int i = 0; i < DAYS_SHOWN; i++) {
            LocalDate date = today.plusDays(i);
            List<String> times = new ArrayList<>();
            for (TimeRange r : hours.on(date.getDayOfWeek())) {
                int first = r.start().toSecondOfDay() / 60;
                int last = r.end().toSecondOfDay() / 60;
                for (int minute = first; minute + duration <= last; minute += SLOT_MINUTES) {
                    LocalTime t = LocalTime.ofSecondOfDay(minute * 60L);
                    LocalDateTime start = date.atTime(t);
                    LocalDateTime end = start.plusMinutes(duration);
                    if (start.isAfter(now) && busy.stream().noneMatch(a -> overlaps(a, start, end))) {
                        times.add(t.toString());
                    }
                }
            }
            if (!times.isEmpty()) {
                days.add(new OpenDayDto(date, times));
            }
        }
        return new OpenSlotsDto(therapistId, duration, zone.getId(), days);
    }

    // ---------- helpers ----------

    /** Checks the hours a therapist entered and turns them into WeeklyHours. */
    static WeeklyHours validate(List<DayHoursDto> days) {
        Map<DayOfWeek, List<TimeRange>> map = new EnumMap<>(DayOfWeek.class);
        Set<DayOfWeek> seen = new HashSet<>();
        for (DayHoursDto d : days == null ? List.<DayHoursDto>of() : days) {
            DayOfWeek day;
            try {
                day = DayOfWeek.valueOf(d.day() == null ? "" : d.day().trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw ApiException.badRequest("Unknown day: " + d.day());
            }
            if (!seen.add(day)) {
                throw ApiException.badRequest(dayName(day) + " is listed twice.");
            }
            List<RangeDto> ranges = d.ranges() == null ? List.of() : d.ranges();
            if (ranges.size() > MAX_BLOCKS_PER_DAY) {
                throw ApiException.badRequest("Up to " + MAX_BLOCKS_PER_DAY + " blocks of hours per day.");
            }
            List<TimeRange> parsed = new ArrayList<>();
            for (RangeDto r : ranges) {
                LocalTime start = time(r.start(), day);
                LocalTime end = time(r.end(), day);
                if (!end.isAfter(start)) {
                    throw ApiException.badRequest(dayName(day) + ": the end time must be after the start time.");
                }
                if (start.plusMinutes(MIN_BLOCK_MINUTES).isAfter(end)) {
                    throw ApiException.badRequest(dayName(day) + ": each block must be at least "
                            + MIN_BLOCK_MINUTES + " minutes.");
                }
                parsed.add(new TimeRange(start, end));
            }
            parsed.sort((a, b) -> a.start().compareTo(b.start()));
            for (int i = 1; i < parsed.size(); i++) {
                if (parsed.get(i).start().isBefore(parsed.get(i - 1).end())) {
                    throw ApiException.badRequest(dayName(day) + ": the blocks of hours overlap.");
                }
            }
            if (!parsed.isEmpty()) {
                map.put(day, parsed);
            }
        }
        return new WeeklyHours(map);
    }

    private static LocalTime time(String text, DayOfWeek day) {
        LocalTime t;
        try {
            t = LocalTime.parse(text == null ? "" : text.trim());
        } catch (DateTimeParseException e) {
            throw ApiException.badRequest(dayName(day) + ": times look like 09:00 or 17:30.");
        }
        if (t.getMinute() % SLOT_MINUTES != 0 || t.getSecond() != 0 || t.getNano() != 0) {
            throw ApiException.badRequest(dayName(day) + ": times must be on the hour or at :15, :30 or :45.");
        }
        return t;
    }

    private static String dayName(DayOfWeek day) {
        String n = day.name().toLowerCase(Locale.ROOT);
        return Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }

    private HoursDto toDto(WeeklyHours hours, boolean usingDefault) {
        List<DayHoursDto> out = new ArrayList<>();
        for (DayOfWeek d : DayOfWeek.values()) {
            out.add(new DayHoursDto(d.name(), hours.on(d).stream()
                    .map(r -> new RangeDto(r.start().toString(), r.end().toString())).toList()));
        }
        return new HoursDto(out, usingDefault, zone.getId());
    }

    private User requireTherapist(Integer therapistId) {
        return users.findById(therapistId == null ? -1 : therapistId)
                .filter(User::isTherapist)
                .orElseThrow(() -> ApiException.forbidden("Only therapists have available hours."));
    }

    private static boolean overlaps(Appointment a, LocalDateTime start, LocalDateTime end) {
        LocalDateTime aStart = a.getScheduledTime();
        LocalDateTime aEnd = aStart.plusMinutes(a.getDuration());
        return start.isBefore(aEnd) && aStart.isBefore(end);
    }
}
