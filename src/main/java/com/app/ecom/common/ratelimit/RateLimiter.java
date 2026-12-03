package com.app.ecom.common.ratelimit;

import com.app.ecom.common.exception.TooManyRequestsException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sliding-window limiter, in memory and per instance. Good enough for one node; with several
 * nodes behind a load balancer, move the counters to Redis (or rate-limit at the proxy).
 */
@Component
public class RateLimiter {

    private static final Duration MAX_WINDOW = Duration.ofHours(1);

    private final Map<String, Deque<Instant>> hits = new ConcurrentHashMap<>();

    /** Records a hit for {@code bucket:key}; throws 429 if there were already {@code limit} hits within {@code window}. */
    public void check(String bucket, String key, int limit, Duration window, String message) {
        if (limit <= 0) {
            return;
        }
        Instant now = Instant.now();
        Deque<Instant> times = hits.computeIfAbsent(bucket + ":" + key, k -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty() && times.peekFirst().isBefore(now.minus(window))) {
                times.pollFirst();
            }
            if (times.size() >= limit) {
                throw new TooManyRequestsException(message);
            }
            times.addLast(now);
        }
    }

    @Scheduled(fixedRate = 600_000)
    public void purge() {
        Instant cutoff = Instant.now().minus(MAX_WINDOW);
        hits.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                return e.getValue().isEmpty() || e.getValue().peekLast().isBefore(cutoff);
            }
        });
    }
}
