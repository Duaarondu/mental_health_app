package com.mentalhealth.mentalhealth_backend.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.mentalhealth.mentalhealth_backend.dto.NoteDtos.NoteDto;
import com.mentalhealth.mentalhealth_backend.dto.NoteDtos.PatientNotesDto;
import com.mentalhealth.mentalhealth_backend.dto.NoteDtos.PatientRowDto;
import com.mentalhealth.mentalhealth_backend.dto.NoteDtos.SaveNoteRequest;
import com.mentalhealth.mentalhealth_backend.security.AppUserPrincipal;
import com.mentalhealth.mentalhealth_backend.service.ClinicalNotesService;

/**
 * Therapists only (SecurityConfig: /api/therapist/**).
 *
 * GET /api/therapist/patients                           my patients, with note counts
 * GET /api/therapist/patients/{clientId}/notes          the care team's notes about one patient
 * PUT /api/therapist/appointments/{appointmentId}/note  {content}: write or update my note for a session
 */
@RestController
public class ClinicalNotesController {

    private final ClinicalNotesService notesService;

    public ClinicalNotesController(ClinicalNotesService notesService) {
        this.notesService = notesService;
    }

    @GetMapping("/api/therapist/patients")
    public List<PatientRowDto> patients(@AuthenticationPrincipal AppUserPrincipal me) {
        return notesService.myPatients(me.getUserId());
    }

    @GetMapping("/api/therapist/patients/{clientId}/notes")
    public PatientNotesDto notes(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Integer clientId) {
        return notesService.notesForTherapist(me.getUserId(), clientId);
    }

    @PutMapping("/api/therapist/appointments/{appointmentId}/note")
    public NoteDto save(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Integer appointmentId,
            @RequestBody SaveNoteRequest req) {
        return notesService.save(me.getUserId(), appointmentId, req == null ? null : req.content());
    }
}
