package com.doctorpointera.dto;

import com.doctorpointera.model.User;

/** Public view of a user: never contains the password hash. */
public record UserResponse(Long id, String email, String fullName, String phone, String role) {
    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getEmail(), u.getFullName(), u.getPhone(), u.getRole().name());
    }
}
