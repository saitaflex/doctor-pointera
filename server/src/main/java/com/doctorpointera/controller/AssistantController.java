package com.doctorpointera.controller;

import com.doctorpointera.ai.BookingAssistantService;
import com.doctorpointera.dto.AssistantRequest;
import com.doctorpointera.dto.AssistantResponse;
import com.doctorpointera.security.AuthUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/assistant")
@RequiredArgsConstructor
public class AssistantController {
    private final BookingAssistantService assistant;

    /** Lets the client show or hide the assistant. */
    @GetMapping("/status")
    public Map<String, Boolean> status() {
        return Map.of("enabled", assistant.isEnabled());
    }

    /** Natural-language request -> understood intent + real free slots to confirm. Patients only. */
    @PostMapping("/booking")
    public AssistantResponse booking(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody AssistantRequest request) {
        return assistant.handle(me, request);
    }
}
