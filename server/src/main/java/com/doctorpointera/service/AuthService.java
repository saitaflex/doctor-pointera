package com.doctorpointera.service;

import com.doctorpointera.dto.LoginRequest;
import com.doctorpointera.dto.RegisterRequest;
import com.doctorpointera.exception.ApiException;
import com.doctorpointera.model.User;
import com.doctorpointera.repository.UserRepository;
import com.doctorpointera.security.LoginAttemptService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final LoginAttemptService loginAttempts;

    @Transactional
    public User register(RegisterRequest req) {
        String email = normalize(req.email());
        if (users.existsByEmail(email)) {
            throw ApiException.conflict("An account with this email already exists");
        }
        User user = User.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(req.password()))
                .fullName(req.fullName().trim())
                .phone(blankToNull(req.phone()))
                .role(req.role())
                .build();
        return users.save(user);
    }

    public User login(LoginRequest req, String clientIp) {
        String email = normalize(req.email());
        if (loginAttempts.isBlocked(clientIp, email)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many failed attempts. Please try again later.");
        }
        try {
            authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, req.password()));
        } catch (AuthenticationException e) {
            loginAttempts.recordFailure(clientIp, email);
            throw new BadCredentialsException("bad credentials");
        }
        loginAttempts.recordSuccess(clientIp, email);
        return users.findByEmail(email).orElseThrow(() -> new BadCredentialsException("bad credentials"));
    }

    public User getById(Long id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("User not found"));
    }

    static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
