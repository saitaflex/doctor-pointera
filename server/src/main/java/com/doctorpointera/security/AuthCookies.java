package com.doctorpointera.security;

import com.doctorpointera.config.AppProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;

/**
 * The JWT travels in an HttpOnly cookie: JavaScript (and therefore an XSS payload) can never read it.
 * SameSite=Strict stops the browser from sending it on cross-site requests (CSRF).
 */
@Component
public class AuthCookies {
    private final AppProperties.Cookie cfg;

    public AuthCookies(AppProperties props) {
        this.cfg = props.cookie();
    }

    public ResponseCookie create(String token, long maxAgeSeconds) {
        return base(token).maxAge(Duration.ofSeconds(maxAgeSeconds)).build();
    }

    public ResponseCookie clear() {
        return base("").maxAge(0).build();
    }

    public Optional<String> read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return Optional.empty();
        return Arrays.stream(cookies)
                .filter(c -> cfg.name().equals(c.getName()))
                .map(Cookie::getValue)
                .filter(v -> !v.isBlank())
                .findFirst();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(cfg.name(), value)
                .httpOnly(true)
                .secure(cfg.secure())
                .sameSite(cfg.sameSite())
                .path("/api");
    }
}
