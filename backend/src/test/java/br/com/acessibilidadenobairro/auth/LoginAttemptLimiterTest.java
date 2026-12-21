package br.com.acessibilidadenobairro.auth;

import br.com.acessibilidadenobairro.shared.exception.TooManyLoginAttemptsException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LoginAttemptLimiterTest {

	private static final String EMAIL = "maria@example.com";
	private static final String IP = "10.0.0.1";

	private MutableClock clock;
	private LoginAttemptLimiter limiter;

	@BeforeEach
	void setUp() {
		clock = new MutableClock(Instant.parse("2026-12-21T22:00:00Z"));
		limiter = new LoginAttemptLimiter(clock);
	}

	@Test
	void allowsFourFailuresAndRefusesAfterTheFifth() {
		failTimes(4, EMAIL, IP);
		assertDoesNotThrow(() -> limiter.checkBlocked(EMAIL, IP));

		limiter.recordFailure(EMAIL, IP);

		assertThrows(TooManyLoginAttemptsException.class, () -> limiter.checkBlocked(EMAIL, IP));
	}

	@Test
	void reportsTheTimeLeftAndFreesTheAccountAfterOneHour() {
		failTimes(5, EMAIL, IP);

		assertEquals(Duration.ofHours(1), remaining(EMAIL, IP));

		clock.advance(Duration.ofMinutes(30));
		assertEquals(Duration.ofMinutes(30), remaining(EMAIL, IP));

		clock.advance(Duration.ofMinutes(30));
		assertDoesNotThrow(() -> limiter.checkBlocked(EMAIL, IP));
	}

	@Test
	void startsCountingFromOneAfterTheBlockEnds() {
		failTimes(5, EMAIL, IP);
		clock.advance(Duration.ofHours(1));

		failTimes(4, EMAIL, IP);

		assertDoesNotThrow(() -> limiter.checkBlocked(EMAIL, IP));
	}

	@Test
	void refusesTheBlockedAccountFromAnotherIp() {
		for (int i = 0; i < 5; i++) {
			limiter.recordFailure(EMAIL, "10.0.1." + i);
		}

		assertThrows(TooManyLoginAttemptsException.class, () -> limiter.checkBlocked(EMAIL, "10.0.9.9"));
	}

	@Test
	void refusesTheBlockedIpForAnotherAccount() {
		for (int i = 0; i < 5; i++) {
			limiter.recordFailure("user" + i + "@example.com", IP);
		}

		assertThrows(TooManyLoginAttemptsException.class, () -> limiter.checkBlocked("other@example.com", IP));
	}

	@Test
	void treatsTheEmailCaseAsTheSameAccount() {
		limiter.recordFailure("Maria@Example.com", "10.0.2.1");
		limiter.recordFailure("MARIA@example.com", "10.0.2.2");
		limiter.recordFailure("maria@example.com", "10.0.2.3");
		limiter.recordFailure("maria@EXAMPLE.com", "10.0.2.4");
		limiter.recordFailure("Maria@example.com", "10.0.2.5");

		assertThrows(TooManyLoginAttemptsException.class, () -> limiter.checkBlocked("maria@example.com", "10.0.2.6"));
	}

	@Test
	void aSuccessClearsTheAccountButNotTheIp() {
		failTimes(4, EMAIL, "10.0.3.1");
		limiter.recordSuccess(EMAIL);
		limiter.recordFailure(EMAIL, "10.0.3.2");
		assertDoesNotThrow(() -> limiter.checkBlocked(EMAIL, "10.0.3.3"));

		for (int i = 0; i < 4; i++) {
			limiter.recordFailure("user" + i + "@example.com", IP);
		}
		limiter.recordFailure("user4@example.com", IP);
		limiter.recordSuccess("user4@example.com");

		assertThrows(TooManyLoginAttemptsException.class, () -> limiter.checkBlocked("new@example.com", IP));
	}

	@Test
	void cleanupRemovesEntriesIdleForMoreThanADay() {
		failTimes(2, EMAIL, IP);
		clock.advance(Duration.ofHours(25));
		limiter.cleanup();

		failTimes(4, EMAIL, IP);

		assertDoesNotThrow(() -> limiter.checkBlocked(EMAIL, IP));
	}

	@Test
	void cleanupKeepsRecentEntries() {
		failTimes(3, EMAIL, IP);
		clock.advance(Duration.ofHours(23));
		limiter.cleanup();

		failTimes(2, EMAIL, IP);

		assertThrows(TooManyLoginAttemptsException.class, () -> limiter.checkBlocked(EMAIL, IP));
	}

	private void failTimes(int times, String email, String ip) {
		for (int i = 0; i < times; i++) {
			limiter.recordFailure(email, ip);
		}
	}

	private Duration remaining(String email, String ip) {
		return assertThrows(TooManyLoginAttemptsException.class, () -> limiter.checkBlocked(email, ip)).getRemaining();
	}

	private static class MutableClock extends Clock {

		private Instant now;

		MutableClock(Instant start) {
			this.now = start;
		}

		void advance(Duration duration) {
			now = now.plus(duration);
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}

		@Override
		public Instant instant() {
			return now;
		}
	}
}
