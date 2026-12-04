package com.doctorpointera.security;

import com.doctorpointera.config.AppProperties;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Brute-force protection: after N failed logins for the same (IP, e-mail) pair,
 * further attempts are refused for a lock period.
 */
@Service
public class LoginAttemptService {
    private static final int MAX_TRACKED_KEYS = 10_000;

    private record Attempts(int count, Instant windowStart) {
    }

    private final ConcurrentHashMap<String, Attempts> attempts = new ConcurrentHashMap<>();
    private final AppProperties.Login cfg;
    private final Clock clock;

    public LoginAttemptService(AppProperties props, Clock clock) {
        this.cfg = props.login();
        this.clock = clock;
    }

    public boolean isBlocked(String ip, String email) {
        Attempts a = attempts.get(key(ip, email));
        return a != null && !expired(a) && a.count() >= cfg.maxAttempts();
    }

    public void recordFailure(String ip, String email) {
        if (attempts.size() > MAX_TRACKED_KEYS) {
            attempts.values().removeIf(this::expired);
        }
        attempts.merge(key(ip, email), new Attempts(1, clock.instant()),
                (old, n) -> expired(old) ? n : new Attempts(old.count() + 1, old.windowStart()));
    }

    public void recordSuccess(String ip, String email) {
        attempts.remove(key(ip, email));
    }

    private boolean expired(Attempts a) {
        return a.windowStart().plus(cfg.lockDuration()).isBefore(clock.instant());
    }

    private static String key(String ip, String email) {
        return ip + "|" + (email == null ? "" : email.trim().toLowerCase(Locale.ROOT));
    }
}
