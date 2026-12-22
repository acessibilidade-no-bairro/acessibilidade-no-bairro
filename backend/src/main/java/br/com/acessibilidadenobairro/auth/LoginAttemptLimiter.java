package br.com.acessibilidadenobairro.auth;

import br.com.acessibilidadenobairro.shared.exception.TooManyLoginAttemptsException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Every attempt takes a place with {@link #reserve} before the password is checked, and gives it back with
 * exactly one of {@link #recordFailure}, {@link #recordSuccess} or {@link #release}.
 * The methods are synchronized because one attempt changes two counters (account and IP) that must agree.
 * The email must already be normalized: it is the key of the account.
 */
@Component
public class LoginAttemptLimiter {
    static final int MAX_FAILURES = 5;
    static final Duration TIME_BLOCKED = Duration.ofHours(1);
    static final Duration IDLE_ENTRY_TTL = Duration.ofHours(24);
    static final Duration IN_PROGRESS_WAIT = Duration.ofSeconds(1);

    private final Clock clock;
    private final Map<String, Entry> accountAttempts = new HashMap<>();
    private final Map<String, Entry> ipAttempts = new HashMap<>();

    // fails + inProgress never goes over MAX_FAILURES, so a blocked entry has no attempt in progress
    private record Entry(int fails, int inProgress, Instant blockedUntil, Instant lastFailureAt) {

    }

    public LoginAttemptLimiter(Clock clock) {
        this.clock = clock;
    }

    public synchronized void reserve(String email, String ip) {
        Instant now = Instant.now(clock);

        Duration accountRemaining = remaining(accountAttempts.get(email), now);
        Duration ipRemaining = remaining(ipAttempts.get(ip), now);

        Duration longest = accountRemaining.compareTo(ipRemaining) > 0 ? accountRemaining : ipRemaining;

        if (!longest.isZero()) {
            throw new TooManyLoginAttemptsException("Too many failed login attempts", longest);
        }

        addInProgress(accountAttempts, email, now);
        addInProgress(ipAttempts, ip, now);
    }

    public synchronized void recordFailure(String email, String ip) {
        Instant now = Instant.now(clock);
        recordFailure(accountAttempts, email, now);
        recordFailure(ipAttempts, ip, now);
    }

    public synchronized void recordSuccess(String email, String ip) {
        accountAttempts.computeIfPresent(email, (key, entry) -> withoutOneInProgress(entry, 0));
        ipAttempts.computeIfPresent(ip, (key, entry) -> withoutOneInProgress(entry, entry.fails()));
    }

    /** The attempt ended without telling if the password was right, for example with the database down. */
    public synchronized void release(String email, String ip) {
        accountAttempts.computeIfPresent(email, (key, entry) -> withoutOneInProgress(entry, entry.fails()));
        ipAttempts.computeIfPresent(ip, (key, entry) -> withoutOneInProgress(entry, entry.fails()));
    }

    @Scheduled(fixedDelay = 10, timeUnit = TimeUnit.MINUTES)
    public synchronized void cleanup() {
        Instant now = Instant.now(clock);
        removeIdleEntries(accountAttempts, now);
        removeIdleEntries(ipAttempts, now);
    }

    private void addInProgress(Map<String, Entry> attempts, String key, Instant now) {
        attempts.compute(key, (k, current) -> current == null || blockExpired(current, now)
                ? new Entry(0, 1, null, null)
                : new Entry(current.fails(), current.inProgress() + 1, null, current.lastFailureAt()));
    }

    private void recordFailure(Map<String, Entry> attempts, String key, Instant now) {
        attempts.computeIfPresent(key, (k, current) -> {
            int fails = current.fails() + 1;
            Instant blockedUntil = fails >= MAX_FAILURES ? now.plus(TIME_BLOCKED) : null;
            return new Entry(fails, current.inProgress() - 1, blockedUntil, now);
        });
    }

    // Null removes the entry: there is nothing left to remember
    private Entry withoutOneInProgress(Entry entry, int fails) {
        int inProgress = entry.inProgress() - 1;
        return fails == 0 && inProgress == 0 ? null : new Entry(fails, inProgress, null, entry.lastFailureAt());
    }

    private void removeIdleEntries(Map<String, Entry> attempts, Instant now) {
        attempts.values().removeIf(entry -> entry.inProgress() == 0
                && !entry.lastFailureAt().plus(IDLE_ENTRY_TTL).isAfter(now));
    }

    private boolean blockExpired(Entry entry, Instant now) {
        return entry.blockedUntil() != null && !entry.blockedUntil().isAfter(now);
    }

    private Duration remaining(Entry entry, Instant now) {
        if (entry == null || blockExpired(entry, now)) {
            return Duration.ZERO;
        }
        if (entry.blockedUntil() != null) {
            return Duration.between(now, entry.blockedUntil());
        }
        return entry.fails() + entry.inProgress() >= MAX_FAILURES ? IN_PROGRESS_WAIT : Duration.ZERO;
    }

}
