package br.com.acessibilidadenobairro.auth;

import br.com.acessibilidadenobairro.shared.exception.TooManyLoginAttemptsException;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

import java.time.Clock;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthControllerSignInLimitTest {

	private static final int REQUESTS = 50;

	private final LoginAttemptLimiter limiter = new LoginAttemptLimiter(Clock.systemUTC());

	@RepeatedTest(20)
	void parallelRequestsTestAtMostFivePasswords() throws Exception {
		AtomicInteger passwordsTested = new AtomicInteger();
		AtomicInteger refused = new AtomicInteger();
		CountDownLatch everyRequestDecided = new CountDownLatch(REQUESTS);
		CountDownLatch finishPasswordCheck = new CountDownLatch(1);

		// No password check ends before every request was either let through or refused
		AuthController controller = controller(authentication -> {
			passwordsTested.incrementAndGet();
			everyRequestDecided.countDown();
			await(finishPasswordCheck);
			throw new BadCredentialsException("Wrong password");
		});

		try (ExecutorService executor = Executors.newFixedThreadPool(REQUESTS)) {
			for (int i = 0; i < REQUESTS; i++) {
				executor.submit(() -> {
					try {
						login(controller);
					} catch (TooManyLoginAttemptsException e) {
						refused.incrementAndGet();
						everyRequestDecided.countDown();
					}
				});
			}
			await(everyRequestDecided);
			finishPasswordCheck.countDown();
		}

		assertEquals(5, passwordsTested.get());
		assertEquals(REQUESTS - 5, refused.get());
		assertThrows(TooManyLoginAttemptsException.class, () -> login(controller));
	}

	@Test
	void anErrorThatIsNotAWrongPasswordDoesNotCount() {
		AuthController controller = controller(authentication -> {
			throw new InternalAuthenticationServiceException("Database is down");
		});

		for (int i = 0; i < 6; i++) {
			assertThrows(InternalAuthenticationServiceException.class, () -> login(controller));
		}
	}

	private AuthController controller(AuthenticationManager authenticationManager) {
		return new AuthController(null, limiter, authenticationManager, new CookieCsrfTokenRepository());
	}

	private void login(AuthController controller) {
		controller.login(new LoginRequest("maria@example.com", "wrong-password"),
				new MockHttpServletRequest(), new MockHttpServletResponse());
	}

	private static void await(CountDownLatch latch) {
		try {
			assertTrue(latch.await(10, TimeUnit.SECONDS), "Timed out");
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}
}
