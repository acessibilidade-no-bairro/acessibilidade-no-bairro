package br.com.acessibilidadenobairro;

import br.com.acessibilidadenobairro.auth.LoginAttemptLimiter;
import br.com.acessibilidadenobairro.user.AppUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Transactional
class LoginRateLimitControllerTests {

	private static final String EMAIL = "maria@example.com";
	private static final String PASSWORD = "segredo123";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private LoginAttemptLimiter loginAttemptLimiter;

	@Autowired
	private AppUserRepository appUserRepository;

	@BeforeEach
	void resetLimiter() throws Exception {
		LoginLimiterTestSupport.clear(loginAttemptLimiter);
		register();
	}

	@Test
	void fiveFailuresPassAndTheSixthIs429WithRetryAfter() throws Exception {
		for (int i = 0; i < 5; i++) {
			login(EMAIL, "wrong-password", "10.1.0." + i).andExpect(status().isUnauthorized());
		}

		String retryAfter = login(EMAIL, "wrong-password", "10.1.0.99")
				.andExpect(status().isTooManyRequests())
				.andExpect(header().exists(HttpHeaders.RETRY_AFTER))
				.andExpect(jsonPath("$.status").value(429))
				.andReturn().getResponse().getHeader(HttpHeaders.RETRY_AFTER);

		long seconds = Long.parseLong(retryAfter);
		assertTrue(seconds > 3500 && seconds <= 3600, "Retry-After was " + seconds);
	}

	@Test
	void theCorrectPasswordIsRefusedWhileBlocked() throws Exception {
		for (int i = 0; i < 5; i++) {
			login(EMAIL, "wrong-password", "10.2.0." + i).andExpect(status().isUnauthorized());
		}

		login(EMAIL, PASSWORD, "10.2.0.99").andExpect(status().isTooManyRequests());
	}

	@Test
	void aCorrectSignInBeforeTheLimitDoesNotBlock() throws Exception {
		for (int i = 0; i < 4; i++) {
			login(EMAIL, "wrong-password", "10.3.0." + i).andExpect(status().isUnauthorized());
		}

		login(EMAIL, PASSWORD, "10.3.0.50").andExpect(status().isOk());

		login(EMAIL, "wrong-password", "10.3.0.51").andExpect(status().isUnauthorized());
		login(EMAIL, PASSWORD, "10.3.0.52").andExpect(status().isOk());
	}

	@Test
	void blocksTheIpAfterFiveFailuresOnDifferentAccounts() throws Exception {
		for (int i = 0; i < 5; i++) {
			login("nobody" + i + "@example.com", "wrong-password", "10.4.0.1").andExpect(status().isUnauthorized());
		}

		login(EMAIL, PASSWORD, "10.4.0.1").andExpect(status().isTooManyRequests());
		login(EMAIL, PASSWORD, "10.4.0.2").andExpect(status().isOk());
	}

	@Test
	void countsEveryLetterCaseOfTheEmailAsTheSameAccount() throws Exception {
		String[] spellings = {"maria@example.com", "Maria@example.com", "MARIA@example.com", "maria@EXAMPLE.com", "Maria@Example.Com"};
		for (int i = 0; i < 5; i++) {
			login(spellings[i], "wrong-password", "10.5.0." + i).andExpect(status().isUnauthorized());
		}

		login("mARIA@example.com", PASSWORD, "10.5.0.99").andExpect(status().isTooManyRequests());
	}

	@Test
	void aDottedCapitalIDoesNotReachABlockedAccount() throws Exception {
		for (int i = 0; i < 5; i++) {
			login(EMAIL, "wrong-password", "10.6.0." + i).andExpect(status().isUnauthorized());
		}

		login("mar\u0130a@example.com", PASSWORD, "10.6.0.99").andExpect(status().isUnauthorized());
	}

	@Test
	void theAccountSearchFindsOnlyTheNormalizedEmail() {
		assertTrue(appUserRepository.findByEmail(EMAIL).isPresent());
		assertTrue(appUserRepository.findByEmail("MARIA@example.com").isEmpty());
	}

	@Test
	void correctSignInsDoNotCountForTheIp() throws Exception {
		for (int i = 0; i < 6; i++) {
			login(EMAIL, PASSWORD, "10.7.0.1").andExpect(status().isOk());
		}
	}

	private void register() throws Exception {
		mockMvc.perform(post("/api/auth/register")
						.with(csrf())
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("name", "Maria", "email", EMAIL, "password", PASSWORD))))
				.andExpect(status().isCreated());
	}

	private ResultActions login(String email, String password, String ip) throws Exception {
		return mockMvc.perform(post("/api/auth/login")
				.with(csrf())
				.with(request -> {
					request.setRemoteAddr(ip);
					return request;
				})
				.contentType(MediaType.APPLICATION_JSON)
				.content(jsonMapper.writeValueAsString(Map.of("email", email, "password", password))));
	}
}
