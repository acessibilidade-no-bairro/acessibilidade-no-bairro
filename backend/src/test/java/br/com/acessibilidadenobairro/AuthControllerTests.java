package br.com.acessibilidadenobairro;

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

// Same context setup as SecurityConfigTests, so Spring reuses it (and its database container).
// @Transactional rolls back each test: MockMvc runs the request in the test's own thread.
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

	// 73 bytes, and 37 "ç" (37 characters but 74 bytes): BCrypt would fail with a 500.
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

	// Wrong password, unknown email, and a password that only matches in its first 72 bytes:
	// all get the same answer, so it does not reveal which emails have an account.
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

		login("maria@example.com", password + "extra")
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

	// Proves the session keeps the login: 404 means the request got past security.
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
