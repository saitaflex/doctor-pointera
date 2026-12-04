package com.doctorpointera.controller;

import com.doctorpointera.dto.AppointmentRequest;
import com.doctorpointera.dto.AppointmentResponse;
import com.doctorpointera.dto.StatusUpdateRequest;
import com.doctorpointera.security.AuthUser;
import com.doctorpointera.service.AppointmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/appointments")
@RequiredArgsConstructor
public class AppointmentController {
    private final AppointmentService appointmentService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentResponse book(@AuthenticationPrincipal AuthUser me, @Valid @RequestBody AppointmentRequest request) {
        return appointmentService.book(me, request);
    }

    /** Patient: own bookings. Doctor: all appointments booked with them. */
    @GetMapping("/my")
    public List<AppointmentResponse> mine(@AuthenticationPrincipal AuthUser me) {
        return appointmentService.mine(me);
    }

    @GetMapping("/doctor")
    public List<AppointmentResponse> doctorSchedule(@AuthenticationPrincipal AuthUser me,
                                                    @RequestParam(required = false)
                                                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return appointmentService.forDoctor(me, date);
    }

    @PutMapping("/{id}/status")
    public AppointmentResponse updateStatus(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                                            @Valid @RequestBody StatusUpdateRequest request) {
        return appointmentService.updateStatus(me, id, request.status(), request.doctorNotes());
    }
}
