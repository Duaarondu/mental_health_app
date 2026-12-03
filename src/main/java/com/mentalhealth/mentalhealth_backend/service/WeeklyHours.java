package com.mentalhealth.mentalhealth_backend.service;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A therapist's weekly available hours, e.g. Monday 9:00-12:00 and 13:00-17:00.
 *
 * Saved in THERAPIST_PROFILE.availabilitySchedule as readable text:
 *   MONDAY=09:00-12:00,13:00-17:00;TUESDAY=09:00-17:00
 * Days that aren't listed are days off. "OFF" means no hours at all. Empty (never set) means the
 * default hours below, so therapists can be booked before they set their own.
 */
public final class WeeklyHours {

    public record TimeRange(LocalTime start, LocalTime end) {
    }

    public static final String NO_HOURS = "OFF";
    /** Until a therapist sets their own hours: every day, 9 AM to 9 PM. */
    public static final WeeklyHours DEFAULT = everyDay(LocalTime.of(9, 0), LocalTime.of(21, 0));

    private final Map<DayOfWeek, List<TimeRange>> days;

    public WeeklyHours(Map<DayOfWeek, List<TimeRange>> days) {
        Map<DayOfWeek, List<TimeRange>> copy = new EnumMap<>(DayOfWeek.class);
        days.forEach((day, ranges) -> {
            if (ranges != null && !ranges.isEmpty()) {
                List<TimeRange> sorted = new ArrayList<>(ranges);
                sorted.sort(Comparator.comparing(TimeRange::start));
                copy.put(day, List.copyOf(sorted));
            }
        });
        this.days = copy;
    }

    private static WeeklyHours everyDay(LocalTime start, LocalTime end) {
        Map<DayOfWeek, List<TimeRange>> all = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek d : DayOfWeek.values()) {
            all.put(d, List.of(new TimeRange(start, end)));
        }
        return new WeeklyHours(all);
    }

    public List<TimeRange> on(DayOfWeek day) {
        return days.getOrDefault(day, List.of());
    }

    public boolean isEmpty() {
        return days.isEmpty();
    }

    /** Does a session from start to start + minutes fit inside one block of hours on that day? */
    public boolean fits(LocalDateTime start, int minutes) {
        LocalDateTime end = start.plusMinutes(minutes);
        if (!end.toLocalDate().equals(start.toLocalDate()) && !end.toLocalTime().equals(LocalTime.MIDNIGHT)) {
            return false;
        }
        LocalTime s = start.toLocalTime();
        LocalTime e = end.toLocalTime();
        for (TimeRange r : on(start.getDayOfWeek())) {
            if (!s.isBefore(r.start()) && !e.isAfter(r.end()) && !e.equals(LocalTime.MIDNIGHT)) {
                return true;
            }
        }
        return false;
    }

    /** The text saved in the database. */
    public String toText() {
        if (days.isEmpty()) {
            return NO_HOURS;
        }
        List<String> parts = new ArrayList<>();
        days.forEach((day, ranges) -> {
            List<String> rs = ranges.stream().map(r -> r.start() + "-" + r.end()).toList();
            parts.add(day.name() + "=" + String.join(",", rs));
        });
        return String.join(";", parts);
    }

    /** Reads the saved text. Empty or unreadable text gives the default hours. */
    public static WeeklyHours fromText(String text) {
        if (text == null || text.isBlank()) {
            return DEFAULT;
        }
        String t = text.trim();
        if (t.equalsIgnoreCase(NO_HOURS)) {
            return new WeeklyHours(Map.of());
        }
        try {
            Map<DayOfWeek, List<TimeRange>> map = new EnumMap<>(DayOfWeek.class);
            for (String part : t.split(";")) {
                String[] dayAndRanges = part.split("=", 2);
                DayOfWeek day = DayOfWeek.valueOf(dayAndRanges[0].trim().toUpperCase(Locale.ROOT));
                List<TimeRange> ranges = new ArrayList<>();
                for (String r : dayAndRanges[1].split(",")) {
                    String[] se = r.trim().split("-");
                    ranges.add(new TimeRange(LocalTime.parse(se[0].trim()), LocalTime.parse(se[1].trim())));
                }
                map.put(day, ranges);
            }
            return new WeeklyHours(map);
        } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException | DateTimeParseException e) {
            return DEFAULT;
        }
    }
}
