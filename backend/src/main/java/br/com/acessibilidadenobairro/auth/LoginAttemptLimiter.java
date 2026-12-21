package br.com.acessibilidadenobairro.auth;

import br.com.acessibilidadenobairro.shared.exception.TooManyLoginAttemptsException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Component
public class LoginAttemptLimiter {
    static final int MAX_FAILURES = 5;
    static final Duration TIME_BLOCKED = Duration.ofHours(1);
    static final Duration IDLE_ENTRY_TTL = Duration.ofHours(24);

    private final Clock clock;
    private final ConcurrentHashMap<String, Entry> accountAttempts = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Entry> ipAttempts = new ConcurrentHashMap<>();

    private record Entry (int fails, Instant blockedUntil, Instant lastFailureAt){

    }

    public LoginAttemptLimiter(Clock clock) {
        this.clock = clock;
    }

    public void recordFailure(String email, String ip) {
        recordFailure(accountAttempts, email.toLowerCase(Locale.ROOT));
        recordFailure(ipAttempts, ip);
    }

    public void recordSuccess(String email) {
        accountAttempts.remove(email.toLowerCase(Locale.ROOT));
    }

    private void recordFailure(ConcurrentHashMap<String, Entry> attempts, String key) {
        Instant now = Instant.now(clock);
        attempts.compute(key, (k, current) -> {
            boolean restart = current == null || blockExpired(current, now);
            int fails = restart ? 1 : current.fails() + 1;
            Instant blockedUntil = fails >= MAX_FAILURES ? now.plus(TIME_BLOCKED) : null;
            return new Entry(fails, blockedUntil, now);
        });
    }

    @Scheduled(fixedDelay = 10, timeUnit = TimeUnit.MINUTES)
    public void cleanup() {
        Instant now = Instant.now(clock);
        removeIdleEntries(accountAttempts, now);
        removeIdleEntries(ipAttempts, now);
    }

    private void removeIdleEntries(ConcurrentHashMap<String, Entry> attempts, Instant now) {
        attempts.values().removeIf(entry -> !entry.lastFailureAt().plus(IDLE_ENTRY_TTL).isAfter(now));
    }

    private boolean blockExpired(Entry entry, Instant now) {
        return entry.blockedUntil() != null && !entry.blockedUntil().isAfter(now);
    }

    public void checkBlocked(String email, String ip) {
        Instant now = Instant.now(clock);

        Duration accountRemaining = remaining(accountAttempts.get(email.toLowerCase(Locale.ROOT)), now);
        Duration ipRemaining = remaining(ipAttempts.get(ip), now);

        Duration longest = accountRemaining.compareTo(ipRemaining) > 0 ? accountRemaining : ipRemaining;

        if (!longest.isZero()) {
            throw new TooManyLoginAttemptsException("Too many failed login attempts", longest);
        }
    }

    private Duration remaining(Entry entry, Instant now) {
        if (entry == null || entry.blockedUntil() == null || blockExpired(entry, now)) {
            return Duration.ZERO;
        }
        return Duration.between(now, entry.blockedUntil());
    }

}
