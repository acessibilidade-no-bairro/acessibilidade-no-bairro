package br.com.acessibilidadenobairro;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class SecurityConfigTests {

	@Autowired
	private MockMvc mockMvc;

	@LocalServerPort
	private int port;

	@ParameterizedTest
	@CsvSource({"/v3/api-docs", "/swagger-ui/index.html"})
	void servesApiDocumentationWithoutLogin(String path) throws Exception {
		mockMvc.perform(get(path))
				.andExpect(status().isOk());
	}

	@Test
	void redirectsToSwaggerUiWithoutLogin() throws Exception {
		mockMvc.perform(get("/swagger-ui.html"))
				.andExpect(status().is3xxRedirection());
	}

	@ParameterizedTest
	@CsvSource({
			"GET, /api/places",
			"GET, /api/places/1",
			"POST, /api/auth/register",
			"POST, /api/auth/login"
	})
	void letsAnonymousRequestsReachPublicRoutes(String method, String path) throws Exception {
		int status = mockMvc.perform(request(HttpMethod.valueOf(method), path).with(csrf()))
				.andReturn().getResponse().getStatus();

		assertNotEquals(401, status);
		assertNotEquals(403, status);
	}

	@ParameterizedTest
	@CsvSource({
			"GET, /api/anything",
			"GET, /api/places/1/assessments",
			"POST, /api/places",
			"PUT, /api/places/1",
			"DELETE, /api/places/1",
			"GET, /api/auth/login"
	})
	void rejectsAnonymousRequestsToProtectedRoutesWith401(String method, String path) throws Exception {
		mockMvc.perform(request(HttpMethod.valueOf(method), path).with(csrf()))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.detail").value("You need to log in"));
	}

	@ParameterizedTest
	@CsvSource({"/api/places", "/api/auth/register", "/api/auth/login"})
	void rejectsWritesWithoutCsrfTokenWith403(String path) throws Exception {
		mockMvc.perform(post(path))
				.andExpect(status().isForbidden())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(403))
				.andExpect(jsonPath("$.detail").value("You don't have permission"));
	}

	@ParameterizedTest
	@CsvSource({"GET, /api/anything, 401", "POST, /api/places, 403"})
	void declaresUtf8OnSecurityErrors(String method, String path, int expectedStatus) throws Exception {
		HttpRequest httpRequest = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
				.method(method, HttpRequest.BodyPublishers.noBody())
				.build();

		try (HttpClient client = HttpClient.newHttpClient()) {
			HttpResponse<String> response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());

			assertEquals(expectedStatus, response.statusCode());
			String contentType = response.headers().firstValue("Content-Type").orElse("");
			assertTrue(contentType.equalsIgnoreCase("application/problem+json;charset=UTF-8"), contentType);
		}
	}

	@Test
	void letsAuthenticatedUsersReachProtectedRoutes() throws Exception {
		mockMvc.perform(get("/api/anything").with(user("person@example.com")))
				.andExpect(status().isNotFound());
	}

	@Test
	@DirtiesContext(methodMode = DirtiesContext.MethodMode.BEFORE_METHOD)
	void acceptsTheCsrfTokenSentBackByASinglePageApp() throws Exception {
		Cookie token = mockMvc.perform(get("/api/places"))
				.andReturn().getResponse().getCookie("XSRF-TOKEN");

		assertNotNull(token);
		assertFalse(token.isHttpOnly(), "JavaScript must be able to read the token");

		mockMvc.perform(post("/api/places")
						.cookie(token)
						.header("X-XSRF-TOKEN", token.getValue()))
				.andExpect(status().isUnauthorized());
	}

	@Test
	@DirtiesContext(methodMode = DirtiesContext.MethodMode.BEFORE_METHOD)
	void givesANewCsrfTokenOnSignIn() throws Exception {
		Cookie before = mockMvc.perform(get("/api/places"))
				.andReturn().getResponse().getCookie("XSRF-TOKEN");
		assertNotNull(before);
		String account = """
				{"name": "Csrf", "email": "csrf@example.com", "password": "segredo123"}""";

		mockMvc.perform(post("/api/auth/register")
						.cookie(before)
						.header("X-XSRF-TOKEN", before.getValue())
						.contentType(MediaType.APPLICATION_JSON)
						.content(account))
				.andExpect(status().isCreated());
		Cookie[] cookies = mockMvc.perform(post("/api/auth/login")
						.cookie(before)
						.header("X-XSRF-TOKEN", before.getValue())
						.contentType(MediaType.APPLICATION_JSON)
						.content(account))
				.andExpect(status().isOk())
				.andReturn().getResponse().getCookies();

		Cookie after = Arrays.stream(cookies)
				.filter(cookie -> cookie.getName().equals("XSRF-TOKEN"))
				.reduce((first, second) -> second)
				.orElseThrow();
		assertFalse(after.getValue().isEmpty());
		assertNotEquals(before.getValue(), after.getValue());
	}
}
