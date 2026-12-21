package br.com.acessibilidadenobairro;

import br.com.acessibilidadenobairro.auth.LoginAttemptLimiter;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

/**
 * The limiter lives in memory and the Spring context is shared by the test classes,
 * so every test that signs in starts from an empty limiter.
 */
final class LoginLimiterTestSupport {

	private LoginLimiterTestSupport() {
	}

	static void clear(LoginAttemptLimiter limiter) {
		((Map<?, ?>) ReflectionTestUtils.getField(limiter, "accountAttempts")).clear();
		((Map<?, ?>) ReflectionTestUtils.getField(limiter, "ipAttempts")).clear();
	}
}
