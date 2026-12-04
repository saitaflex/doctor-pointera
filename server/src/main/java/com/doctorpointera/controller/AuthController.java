package com.doctorpointera.controller;

import com.doctorpointera.dto.LoginRequest;
import com.doctorpointera.dto.RegisterRequest;
import com.doctorpointera.dto.UserResponse;
import com.doctorpointera.model.User;
import com.doctorpointera.security.AuthCookies;
import com.doctorpointera.security.AuthUser;
import com.doctorpointera.security.JwtService;
import com.doctorpointera.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final JwtService jwtService;
    private final AuthCookies cookies;

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        return withSession(authService.register(request), HttpStatus.CREATED);
    }

    @PostMapping("/login")
    public ResponseEntity<UserResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        // getRemoteAddr(): X-Forwarded-For is client-controlled and is deliberately not trusted here.
        return withSession(authService.login(request, http.getRemoteAddr()), HttpStatus.OK);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookies.clear().toString()).build();
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal AuthUser user) {
        return UserResponse.from(authService.getById(user.id()));
    }

    /** The token is only ever sent as an HttpOnly cookie, never in the JSON body. */
    private ResponseEntity<UserResponse> withSession(User user, HttpStatus status) {
        String token = jwtService.generate(user);
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, cookies.create(token, jwtService.expirationSeconds()).toString())
                .body(UserResponse.from(user));
    }
}
