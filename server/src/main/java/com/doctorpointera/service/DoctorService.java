package com.doctorpointera.service;

import com.doctorpointera.dto.AvailabilityDto;
import com.doctorpointera.dto.DoctorProfileRequest;
import com.doctorpointera.dto.DoctorResponse;
import com.doctorpointera.exception.ApiException;
import com.doctorpointera.model.DoctorAvailability;
import com.doctorpointera.model.DoctorProfile;
import com.doctorpointera.model.Role;
import com.doctorpointera.model.User;
import com.doctorpointera.repository.DoctorAvailabilityRepository;
import com.doctorpointera.repository.DoctorProfileRepository;
import com.doctorpointera.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DoctorService {
    public static final int MAX_AVAILABILITY_WINDOWS = 50;

    private final DoctorProfileRepository profiles;
    private final DoctorAvailabilityRepository availability;
    private final UserRepository users;

    @Transactional(readOnly = true)
    public List<DoctorResponse> search(String specialty, String city) {
        return profiles.search(clean(specialty), clean(city)).stream().map(DoctorResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public DoctorResponse getPublic(Long id) {
        return profiles.findWithUserById(id).map(DoctorResponse::from)
                .orElseThrow(() -> ApiException.notFound("Doctor not found"));
    }

    @Transactional(readOnly = true)
    public DoctorResponse getMyProfile(Long userId) {
        return DoctorResponse.from(requireProfileOf(userId));
    }

    @Transactional
    public DoctorResponse saveMyProfile(Long userId, DoctorProfileRequest req) {
        User user = users.findById(userId).orElseThrow(() -> ApiException.notFound("User not found"));
        if (user.getRole() != Role.DOCTOR) {
            throw ApiException.forbidden("Only doctors can have a profile");
        }
        DoctorProfile p = profiles.findByUserId(userId).orElseGet(() -> DoctorProfile.builder().user(user).build());
        p.setSpecialization(req.specialization().trim());
        p.setClinicAddress(req.clinicAddress().trim());
        p.setCity(req.city().trim());
        p.setConsultationFee(req.consultationFee());
        p.setBio(req.bio() == null || req.bio().isBlank() ? null : req.bio().trim());
        p.setSlotDurationMinutes(req.slotDurationMinutes());
        return DoctorResponse.from(profiles.save(p));
    }

    @Transactional(readOnly = true)
    public List<AvailabilityDto> getMyAvailability(Long userId) {
        DoctorProfile p = requireProfileOf(userId);
        return availability.findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(p.getId()).stream()
                .map(AvailabilityDto::from).toList();
    }

    /** Replaces the doctor's weekly schedule. Windows must be valid and must not overlap on the same day. */
    @Transactional
    public List<AvailabilityDto> replaceMyAvailability(Long userId, List<AvailabilityDto> windows) {
        DoctorProfile p = requireProfileOf(userId);
        if (windows.size() > MAX_AVAILABILITY_WINDOWS) {
            throw ApiException.badRequest("At most " + MAX_AVAILABILITY_WINDOWS + " availability windows allowed");
        }
        List<AvailabilityDto> sorted = new ArrayList<>(windows);
        sorted.sort(Comparator.comparing(AvailabilityDto::dayOfWeek).thenComparing(AvailabilityDto::startTime));
        for (int i = 0; i < sorted.size(); i++) {
            AvailabilityDto w = sorted.get(i);
            if (!w.startTime().isBefore(w.endTime())) {
                throw ApiException.badRequest("Start time must be before end time (" + w.dayOfWeek() + ")");
            }
            if (i > 0) {
                AvailabilityDto prev = sorted.get(i - 1);
                if (prev.dayOfWeek() == w.dayOfWeek() && w.startTime().isBefore(prev.endTime())) {
                    throw ApiException.badRequest("Availability windows overlap on " + w.dayOfWeek());
                }
            }
        }
        availability.deleteAllForDoctor(p.getId());
        availability.saveAll(sorted.stream().map(w -> DoctorAvailability.builder()
                .doctor(p).dayOfWeek(w.dayOfWeek()).startTime(w.startTime()).endTime(w.endTime())
                .build()).toList());
        return sorted;
    }

    DoctorProfile requireProfileOf(Long userId) {
        return profiles.findByUserId(userId)
                .orElseThrow(() -> ApiException.notFound("Please complete your doctor profile first"));
    }

    private static String clean(String s) {
        if (s == null || s.isBlank()) return null;
        String t = s.trim();
        return t.length() > 100 ? t.substring(0, 100) : t;
    }
}
