package com.mentalhealth.mentalhealth_backend.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mentalhealth.mentalhealth_backend.dto.AdminDtos.LogEntryDto;
import com.mentalhealth.mentalhealth_backend.dto.AdminDtos.ReasonRequest;
import com.mentalhealth.mentalhealth_backend.dto.AdminDtos.SummaryDto;
import com.mentalhealth.mentalhealth_backend.dto.AdminDtos.TherapistDto;
import com.mentalhealth.mentalhealth_backend.dto.AdminDtos.UserRowDto;
import com.mentalhealth.mentalhealth_backend.security.AppUserPrincipal;
import com.mentalhealth.mentalhealth_backend.service.AdminService;

/**
 * Admin only (SecurityConfig: /api/admin/** needs ROLE_ADMIN).
 *
 * GET  /api/admin/summary                        the report (counts only)
 * GET  /api/admin/therapists                     all therapists, waiting for verification first
 * POST /api/admin/therapists/{id}/verify         approve a therapist (patients can then book them)
 * POST /api/admin/therapists/{id}/revoke         remove verification {reason}
 * GET  /api/admin/users?q=                       search accounts by username or name
 * POST /api/admin/users/{id}/suspend             block sign-in and sign out everywhere {reason}
 * POST /api/admin/users/{id}/restore             allow sign-in again
 * GET  /api/admin/activity                       the last 100 admin actions
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/summary")
    public SummaryDto summary(@AuthenticationPrincipal AppUserPrincipal me) {
        return adminService.summary(me.getUserId());
    }

    @GetMapping("/therapists")
    public List<TherapistDto> therapists(@AuthenticationPrincipal AppUserPrincipal me) {
        return adminService.therapists(me.getUserId());
    }

    @PostMapping("/therapists/{id}/verify")
    public TherapistDto verify(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Integer id) {
        return adminService.verifyTherapist(me.getUserId(), id);
    }

    @PostMapping("/therapists/{id}/revoke")
    public TherapistDto revoke(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Integer id,
            @RequestBody(required = false) ReasonRequest req) {
        return adminService.revokeVerification(me.getUserId(), id, req == null ? null : req.reason());
    }

    @GetMapping("/users")
    public List<UserRowDto> users(@AuthenticationPrincipal AppUserPrincipal me,
            @RequestParam(name = "q", required = false) String q) {
        return adminService.users(me.getUserId(), q);
    }

    @PostMapping("/users/{id}/suspend")
    public UserRowDto suspend(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Integer id,
            @RequestBody(required = false) ReasonRequest req) {
        return adminService.suspend(me.getUserId(), id, req == null ? null : req.reason());
    }

    @PostMapping("/users/{id}/restore")
    public UserRowDto restore(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Integer id) {
        return adminService.restore(me.getUserId(), id);
    }

    @GetMapping("/activity")
    public List<LogEntryDto> activity(@AuthenticationPrincipal AppUserPrincipal me) {
        return adminService.activity(me.getUserId());
    }
}
