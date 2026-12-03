package com.mentalhealth.mentalhealth_backend.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mentalhealth.mentalhealth_backend.dto.AvailabilityDtos.HoursDto;
import com.mentalhealth.mentalhealth_backend.dto.AvailabilityDtos.OpenSlotsDto;
import com.mentalhealth.mentalhealth_backend.dto.AvailabilityDtos.UpdateHoursRequest;
import com.mentalhealth.mentalhealth_backend.security.AppUserPrincipal;
import com.mentalhealth.mentalhealth_backend.service.AvailabilityService;

/**
 * GET /api/therapist/availability            my weekly hours (therapists)
 * PUT /api/therapist/availability            {days: [{day: "MONDAY", ranges: [{start: "09:00", end: "17:00"}]}]}
 * GET /api/therapists/{id}/slots?duration=50 open start times for the next 14 days (signed in)
 */
@RestController
public class AvailabilityController {

    private final AvailabilityService availabilityService;

    public AvailabilityController(AvailabilityService availabilityService) {
        this.availabilityService = availabilityService;
    }

    @GetMapping("/api/therapist/availability")
    public HoursDto myHours(@AuthenticationPrincipal AppUserPrincipal me) {
        return availabilityService.myHours(me.getUserId());
    }

    @PutMapping("/api/therapist/availability")
    public HoursDto updateMyHours(@AuthenticationPrincipal AppUserPrincipal me, @RequestBody UpdateHoursRequest req) {
        return availabilityService.updateMyHours(me.getUserId(), req == null ? null : req.days());
    }

    @GetMapping("/api/therapists/{id}/slots")
    public OpenSlotsDto slots(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Integer id,
            @RequestParam(name = "duration", defaultValue = "50") Integer duration) {
        return availabilityService.openSlots(id, me.getUserId(), duration);
    }
}
