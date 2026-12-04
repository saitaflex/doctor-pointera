package com.doctorpointera.security;

import com.doctorpointera.model.Role;

/** The authenticated principal placed in the SecurityContext by {@link JwtAuthFilter}. */
public record AuthUser(Long id, String email, Role role) {
}
