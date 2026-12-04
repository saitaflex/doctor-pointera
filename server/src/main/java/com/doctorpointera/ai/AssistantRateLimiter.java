package com.doctorpointera.ai;

import com.doctorpointera.config.AppProperties;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/** Caps AI calls per user (protects the API key's quota and cost from abuse). */
@Component
public class AssistantRateLimiter {
    private record Window(Instant start, int count) {
    }

    private final ConcurrentHashMap<Long, Window> windows = new ConcurrentHashMap<>();
    private final AppProperties.Ai cfg;
    private final Clock clock;

    public AssistantRateLimiter(AppProperties props, Clock clock) {
        this.cfg = props.ai();
        this.clock = clock;
    }

    /** Counts the call and returns false when the user is over the limit. */
    public boolean tryAcquire(Long userId) {
        Instant now = clock.instant();
        if (windows.size() > 10_000) windows.values().removeIf(w -> w.start().plus(cfg.window()).isBefore(now));
        Window w = windows.compute(userId, (id, old) ->
                old == null || old.start().plus(cfg.window()).isBefore(now) ? new Window(now, 1) : new Window(old.start(), old.count() + 1));
        return w.count() <= cfg.maxRequests();
    }
}
