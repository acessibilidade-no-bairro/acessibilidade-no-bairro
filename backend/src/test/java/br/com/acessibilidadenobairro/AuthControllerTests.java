package br.com.acessibilidadenobairro;

import br.com.acessibilidadenobairro.auth.LoginAttemptLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Transactional
class AuthControllerTests {

	private static final String PASSWORD = "segredo123";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private LoginAttemptLimiter loginAttemptLimiter;

	@BeforeEach
	void resetLimiter() {
		LoginLimiterTestSupport.clear(loginAttemptLimiter);
	}

	@Test
	void registersAUserWithoutShowingThePassword() throws Exception {
		register("Maria", "maria@example.com", PASSWORD)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.name").value("Maria"))
				.andExpect(jsonPath("$.email").value("maria@example.com"))
				.andExpect(jsonPath("$.password").doesNotExist())
				.andExpect(jsonPath("$.passwordHash").doesNotExist());
	}

	@Test
	void storesTheEmailInLowerCase() throws Exception {
		register("Maria", "Maria@Example.com", PASSWORD)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.email").value("maria@example.com"));
	}

	@Test
	void storesOnlyAHashOfThePassword() throws Exception {
		register("Maria", "maria@example.com", PASSWORD).andExpect(status().isCreated());

		String hash = jdbcTemplate.queryForObject(
				"SELECT password_hash FROM app_user WHERE email = ?", String.class, "maria@example.com");

		assertNotEquals(PASSWORD, hash);
		assertTrue(hash.startsWith("$2"), hash);
		assertTrue(passwordEncoder.matches(PASSWORD, hash));
	}

	@ParameterizedTest
	@CsvSource({"maria@example.com", "MARIA@example.com"})
	void rejectsAnEmailAlreadyInUseIgnoringCase(String secondEmail) throws Exception {
		register("Maria", "maria@example.com", PASSWORD).andExpect(status().isCreated());

		register("Other Maria", secondEmail, PASSWORD)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.detail").value("This email is already in use"));
	}

	@ParameterizedTest
	@CsvSource({
			"'',    maria@example.com, segredo123, name",
			"Maria, not-an-email,      segredo123, email",
			"Maria, maria@example.com, 1234567,    password"
	})
	void rejectsInvalidFields(String name, String email, String password, String field) throws Exception {
		register(name, email, password)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.length()").value(1))
				.andExpect(jsonPath("$.errors[0].field").value(field));
	}

	@Test
	void acceptsAPasswordWithExactly8Characters() throws Exception {
		register("Maria", "maria@example.com", "12345678").andExpect(status().isCreated());
	}

	@Test
	void acceptsAPasswordWithExactly72Bytes() throws Exception {
		register("Maria", "maria@example.com", "a".repeat(72)).andExpect(status().isCreated());
	}

	@ParameterizedTest
	@CsvSource({"a, 73", "ç, 37"})
	void rejectsAPasswordLongerThan72Bytes(String letter, int times) throws Exception {
		register("Maria", "maria@example.com", letter.repeat(times))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("password"))
				.andExpect(jsonPath("$.errors[0].message").value(
						"Password is too long. Use at most 72 bytes (accented letters count as 2, emoji as 4)"));
	}

	@ParameterizedTest
	@CsvSource({"maria@example.com", "MARIA@Example.com"})
	void signsInIgnoringTheEmailCase(String email) throws Exception {
		register("Maria", "maria@example.com", PASSWORD).andExpect(status().isCreated());

		login(email, PASSWORD)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.name").value("Maria"))
				.andExpect(jsonPath("$.email").value("maria@example.com"));
	}

	@ParameterizedTest
	@CsvSource({
			"maria@example.com,   wrong-password",
			"nobody@example.com,  segredo123"
	})
	void rejectsAWrongSignInWithTheSameMessage(String email, String password) throws Exception {
		register("Maria", "maria@example.com", PASSWORD).andExpect(status().isCreated());

		login(email, password)
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.detail").value("Invalid email or password"));
	}

	@Test
	void rejectsAPasswordThatOnlyMatchesInItsFirst72Bytes() throws Exception {
		String password = "a".repeat(72);
		register("Maria", "maria@example.com", password).andExpect(status().isCreated());

		login("maria@example.com", password + "x")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.detail").value("Invalid email or password"));
	}

	@ParameterizedTest
	@CsvSource({"'', segredo123, email", "maria@example.com, '', password"})
	void rejectsBlankSignInFields(String email, String password, String field) throws Exception {
		login(email, password)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value(field));
	}

	@Test
	void acceptsASignInEmailWith254Characters() throws Exception {
		register("Maria", emailWithLength(254), PASSWORD).andExpect(status().isCreated());

		login(emailWithLength(254), PASSWORD).andExpect(status().isOk());
	}

	@Test
	void rejectsASignInEmailWith255Characters() throws Exception {
		login(emailWithLength(255), PASSWORD)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.length()").value(1))
				.andExpect(jsonPath("$.errors[0].field").value("email"));
	}

	@Test
	void keepsTheUserSignedInThroughTheSession() throws Exception {
		register("Maria", "maria@example.com", PASSWORD).andExpect(status().isCreated());

		MvcResult result = login("maria@example.com", PASSWORD).andExpect(status().isOk()).andReturn();
		MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
		assertNotNull(session);

		mockMvc.perform(get("/api/anything").session(session))
				.andExpect(status().isNotFound());
		mockMvc.perform(get("/api/anything"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void acceptsANameWith100AndAnEmailWith254Characters() throws Exception {
		register("n".repeat(100), emailWithLength(254), PASSWORD).andExpect(status().isCreated());
	}

	@Test
	void rejectsANameWith101Characters() throws Exception {
		register("n".repeat(101), "maria@example.com", PASSWORD)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.length()").value(1))
				.andExpect(jsonPath("$.errors[0].field").value("name"));
	}

	@Test
	void rejectsAnEmailWith255Characters() throws Exception {
		register("Maria", emailWithLength(255), PASSWORD)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.length()").value(1))
				.andExpect(jsonPath("$.errors[0].field").value("email"));
	}

	@Test
	void changesTheSessionIdOnSignIn() throws Exception {
		register("Maria", "maria@example.com", PASSWORD).andExpect(status().isCreated());
		MockHttpSession session = new MockHttpSession();
		String idBeforeSignIn = session.getId();

		mockMvc.perform(post("/api/auth/login")
						.session(session)
						.with(csrf())
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(Map.of("email", "maria@example.com", "password", PASSWORD))))
				.andExpect(status().isOk());

		assertNotEquals(idBeforeSignIn, session.getId());
	}

	@Test
	void signsOutAndTheOldSessionStopsWorking() throws Exception {
		MockHttpSession session = signedInSession();

		mockMvc.perform(post("/api/auth/logout").session(session).with(csrf()))
				.andExpect(status().isNoContent());

		assertTrue(session.isInvalid());
		mockMvc.perform(get("/api/anything").session(session))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void rejectsSignOutWithoutTheCsrfToken() throws Exception {
		MockHttpSession session = signedInSession();

		mockMvc.perform(post("/api/auth/logout").session(session))
				.andExpect(status().isForbidden());

		mockMvc.perform(get("/api/anything").session(session))
				.andExpect(status().isNotFound());
	}

	@Test
	void signsOutWithoutBeingSignedInAsANoOp() throws Exception {
		mockMvc.perform(post("/api/auth/logout").with(csrf()))
				.andExpect(status().isNoContent());
	}

	@Test
	void doesNotSignOutWithGet() throws Exception {
		MockHttpSession session = signedInSession();

		mockMvc.perform(get("/api/auth/logout").session(session))
				.andExpect(status().is4xxClientError());

		mockMvc.perform(get("/api/anything").session(session))
				.andExpect(status().isNotFound());
	}

	private MockHttpSession signedInSession() throws Exception {
		register("Maria", "maria@example.com", PASSWORD).andExpect(status().isCreated());
		MvcResult result = login("maria@example.com", PASSWORD).andExpect(status().isOk()).andReturn();
		MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
		assertNotNull(session);
		return session;
	}

	@ParameterizedTest
	@CsvSource({"name", "email"})
	void rejectsSignUpWithTheNullCharacter(String field) throws Exception {
		String name = field.equals("name") ? "Maria\u0000" : "Maria";
		String email = field.equals("email") ? "maria\u0000@example.com" : "maria@example.com";

		register(name, email, PASSWORD)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value(field));
	}

	@Test
	void rejectsSignInWithTheNullCharacter() throws Exception {
		login("maria\u0000@example.com", PASSWORD)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("email"));
	}

	private static String emailWithLength(int length) {
		StringBuilder domain = new StringBuilder();
		int remaining = length - 65;
		while (remaining > 0) {
			if (!domain.isEmpty()) {
				domain.append('.');
				remaining--;
			}
			int label = Math.min(63, remaining);
			domain.append("b".repeat(label));
			remaining -= label;
		}
		return "a".repeat(64) + "@" + domain;
	}

	private ResultActions login(String email, String password) throws Exception {
		return mockMvc.perform(post("/api/auth/login")
				.with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content(json(Map.of("email", email, "password", password))));
	}

	private ResultActions register(String name, String email, String password) throws Exception {
		return mockMvc.perform(post("/api/auth/register")
				.with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content(json(Map.of("name", name, "email", email, "password", password))));
	}

	private String json(Map<String, String> body) {
		return jsonMapper.writeValueAsString(body);
	}
}
