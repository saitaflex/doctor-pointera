package com.doctorpointera.controller;

import com.doctorpointera.dto.AvailabilityDto;
import com.doctorpointera.dto.DoctorProfileRequest;
import com.doctorpointera.dto.DoctorResponse;
import com.doctorpointera.security.AuthUser;
import com.doctorpointera.service.AppointmentService;
import com.doctorpointera.service.DoctorService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@RestController
@RequestMapping("/api/doctors")
@RequiredArgsConstructor
@Validated
public class DoctorController {
    private final DoctorService doctorService;
    private final AppointmentService appointmentService;

    // ---------- public catalogue ----------

    @GetMapping
    public List<DoctorResponse> search(@RequestParam(required = false) @Size(max = 100) String specialty,
                                       @RequestParam(required = false) @Size(max = 100) String city) {
        return doctorService.search(specialty, city);
    }

    @GetMapping("/{id}")
    public DoctorResponse get(@PathVariable Long id) {
        return doctorService.getPublic(id);
    }

    @GetMapping("/{id}/slots")
    public List<LocalTime> slots(@PathVariable Long id,
                                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return appointmentService.availableSlots(id, date);
    }

    // ---------- logged-in doctor ("me") ----------

    @GetMapping("/me/profile")
    public DoctorResponse myProfile(@AuthenticationPrincipal AuthUser me) {
        return doctorService.getMyProfile(me.id());
    }

    @PutMapping("/me/profile")
    public DoctorResponse saveProfile(@AuthenticationPrincipal AuthUser me,
                                      @Valid @RequestBody DoctorProfileRequest request) {
        return doctorService.saveMyProfile(me.id(), request);
    }

    @GetMapping("/me/availability")
    public List<AvailabilityDto> myAvailability(@AuthenticationPrincipal AuthUser me) {
        return doctorService.getMyAvailability(me.id());
    }

    @PutMapping("/me/availability")
    public List<AvailabilityDto> setAvailability(@AuthenticationPrincipal AuthUser me,
                                                 @RequestBody @Size(max = DoctorService.MAX_AVAILABILITY_WINDOWS)
                                                 List<@Valid AvailabilityDto> windows) {
        return doctorService.replaceMyAvailability(me.id(), windows);
    }
}
