package com.mentalhealth.mentalhealth_backend.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mentalhealth.mentalhealth_backend.dto.CallDtos.JoinDto;
import com.mentalhealth.mentalhealth_backend.dto.CallDtos.SignalRequest;
import com.mentalhealth.mentalhealth_backend.dto.CallDtos.StateDto;
import com.mentalhealth.mentalhealth_backend.security.AppUserPrincipal;
import com.mentalhealth.mentalhealth_backend.service.ApiException;
import com.mentalhealth.mentalhealth_backend.service.CallService;

/**
 * Voice calls (only the patient and therapist of the appointment).
 *
 * POST /api/calls/appointments/{appointmentId}/join   join or rejoin the call for a session
 * GET  /api/calls/{callId}?after={lastSignalId}        new signals + whether the other person is in
 * POST /api/calls/{callId}/signals                    {type, payload} for the other person's browser
 * POST /api/calls/{callId}/leave                      leave the call
 */
@RestController
@RequestMapping("/api/calls")
public class CallController {

    private final CallService callService;

    public CallController(CallService callService) {
        this.callService = callService;
    }

    @PostMapping("/appointments/{appointmentId}/join")
    public JoinDto join(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Integer appointmentId) {
        return callService.join(me.getUserId(), appointmentId);
    }

    @GetMapping("/{callId}")
    public StateDto state(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Integer callId,
            @RequestParam(name = "after", required = false) Integer after) {
        return callService.state(me.getUserId(), callId, after);
    }

    @PostMapping("/{callId}/signals")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void signal(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Integer callId,
            @RequestBody SignalRequest req) {
        if (req == null) {
            throw ApiException.badRequest("Missing signal.");
        }
        callService.signal(me.getUserId(), callId, req.type(), req.payload());
    }

    @PostMapping("/{callId}/leave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leave(@AuthenticationPrincipal AppUserPrincipal me, @PathVariable Integer callId) {
        callService.leave(me.getUserId(), callId);
    }
}
