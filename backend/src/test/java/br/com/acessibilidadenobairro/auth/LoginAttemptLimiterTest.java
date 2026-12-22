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
		assertAllowed(EMAIL, IP);

		fail(EMAIL, IP);

		assertRefused(EMAIL, IP);
	}

	@Test
	void reportsTheTimeLeftAndFreesTheAccountAfterOneHour() {
		failTimes(5, EMAIL, IP);

		assertEquals(Duration.ofHours(1), remaining(EMAIL, IP));

		clock.advance(Duration.ofMinutes(30));
		assertEquals(Duration.ofMinutes(30), remaining(EMAIL, IP));

		clock.advance(Duration.ofMinutes(30));
		assertAllowed(EMAIL, IP);
	}

	@Test
	void startsCountingFromOneAfterTheBlockEnds() {
		failTimes(5, EMAIL, IP);
		clock.advance(Duration.ofHours(1));

		failTimes(4, EMAIL, IP);

		assertAllowed(EMAIL, IP);
	}

	@Test
	void refusesTheBlockedAccountFromAnotherIp() {
		for (int i = 0; i < 5; i++) {
			fail(EMAIL, "10.0.1." + i);
		}

		assertRefused(EMAIL, "10.0.9.9");
	}

	@Test
	void refusesTheBlockedIpForAnotherAccount() {
		for (int i = 0; i < 5; i++) {
			fail("user" + i + "@example.com", IP);
		}

		assertRefused("other@example.com", IP);
	}

	@Test
	void aSuccessClearsTheAccountButNotTheIp() {
		failTimes(4, EMAIL, "10.0.3.1");
		succeed(EMAIL, "10.0.3.1");
		fail(EMAIL, "10.0.3.2");
		assertAllowed(EMAIL, "10.0.3.3");

		for (int i = 0; i < 4; i++) {
			fail("user" + i + "@example.com", IP);
		}
		fail("user4@example.com", IP);
		succeed("user4@example.com", "10.0.3.4");

		assertRefused("new@example.com", IP);
	}

	@Test
	void cleanupRemovesEntriesIdleForMoreThanADay() {
		failTimes(2, EMAIL, IP);
		clock.advance(Duration.ofHours(25));
		limiter.cleanup();

		failTimes(4, EMAIL, IP);

		assertAllowed(EMAIL, IP);
	}

	@Test
	void cleanupKeepsRecentEntries() {
		failTimes(3, EMAIL, IP);
		clock.advance(Duration.ofHours(23));
		limiter.cleanup();

		failTimes(2, EMAIL, IP);

		assertRefused(EMAIL, IP);
	}

	@Test
	void attemptsInProgressTakeThePlaceOfAFailure() {
		failTimes(3, EMAIL, IP);
		limiter.reserve(EMAIL, IP);
		limiter.reserve(EMAIL, IP);

		assertEquals(Duration.ofSeconds(1), remaining(EMAIL, "10.0.4.1"));
		assertEquals(Duration.ofSeconds(1), remaining("other@example.com", IP));

		limiter.release(EMAIL, IP);
		assertAllowed(EMAIL, IP);
	}

	@Test
	void aRefusedAttemptTakesNoPlace() {
		failTimes(5, "other@example.com", IP);
		for (int i = 0; i < 5; i++) {
			assertRefused(EMAIL, IP);
		}
		assertAllowed(EMAIL, "10.0.5.1");

		failTimes(5, EMAIL, "10.0.5.2");
		for (int i = 0; i < 5; i++) {
			assertRefused(EMAIL, "10.0.5.3");
		}
		assertAllowed("new@example.com", "10.0.5.3");
	}

	@Test
	void refusedAttemptsDoNotExtendTheBlock() {
		failTimes(5, EMAIL, IP);
		clock.advance(Duration.ofMinutes(59));
		assertRefused(EMAIL, IP);

		clock.advance(Duration.ofMinutes(1));

		assertAllowed(EMAIL, IP);
	}

	@Test
	void theHourStartsWhenTheFifthFailureEnds() {
		failTimes(4, EMAIL, IP);
		limiter.reserve(EMAIL, IP);
		clock.advance(Duration.ofMinutes(1));

		limiter.recordFailure(EMAIL, IP);

		assertEquals(Duration.ofHours(1), remaining(EMAIL, IP));
	}

	@Test
	void aSuccessKeepsTheOtherAttemptsInProgress() {
		for (int i = 0; i < 5; i++) {
			limiter.reserve(EMAIL, IP);
		}

		limiter.recordSuccess(EMAIL, IP);
		for (int i = 0; i < 4; i++) {
			limiter.recordFailure(EMAIL, IP);
		}
		assertAllowed(EMAIL, IP);

		fail(EMAIL, IP);
		assertRefused(EMAIL, "10.0.6.1");
		assertRefused("other@example.com", IP);
	}

	@Test
	void aSuccessGivesBackOnlyItsOwnPlaceOfTheIp() {
		failTimes(4, "other@example.com", IP);
		for (int i = 0; i < 6; i++) {
			succeed(EMAIL, IP);
		}

		fail(EMAIL, IP);

		assertRefused(EMAIL, IP);
	}

	@Test
	void cleanupKeepsAttemptsInProgress() {
		failTimes(4, EMAIL, IP);
		limiter.reserve(EMAIL, IP);
		clock.advance(Duration.ofHours(25));

		limiter.cleanup();

		assertRefused(EMAIL, IP);
	}

	@Test
	void cleanupAcceptsAFirstAttemptInProgress() {
		limiter.reserve(EMAIL, IP);

		assertDoesNotThrow(() -> limiter.cleanup());
	}

	private void assertAllowed(String email, String ip) {
		assertDoesNotThrow(() -> limiter.reserve(email, ip));
		limiter.release(email, ip);
	}

	private void assertRefused(String email, String ip) {
		assertThrows(TooManyLoginAttemptsException.class, () -> limiter.reserve(email, ip));
	}

	private void fail(String email, String ip) {
		limiter.reserve(email, ip);
		limiter.recordFailure(email, ip);
	}

	private void succeed(String email, String ip) {
		limiter.reserve(email, ip);
		limiter.recordSuccess(email, ip);
	}

	private void failTimes(int times, String email, String ip) {
		for (int i = 0; i < times; i++) {
			fail(email, ip);
		}
	}

	private Duration remaining(String email, String ip) {
		return assertThrows(TooManyLoginAttemptsException.class, () -> limiter.reserve(email, ip)).getRemaining();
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
