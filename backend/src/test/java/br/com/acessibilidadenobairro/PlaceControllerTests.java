package br.com.acessibilidadenobairro;

import br.com.acessibilidadenobairro.place.PlaceCategory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Transactional
class   PlaceControllerTests {

	private static final String EMAIL = "maria@example.com";
	private static final String PASSWORD = "segredo123";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	private MockHttpSession session;

	@BeforeEach
	void signIn() throws Exception {
		mockMvc.perform(post("/api/auth/register")
						.with(csrf())
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(Map.of("name", "Maria", "email", EMAIL, "password", PASSWORD))))
				.andExpect(status().isCreated());

		MvcResult result = mockMvc.perform(post("/api/auth/login")
						.with(csrf())
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(Map.of("email", EMAIL, "password", PASSWORD))))
				.andExpect(status().isOk())
				.andReturn();

		session = (MockHttpSession) result.getRequest().getSession(false);
		assertNotNull(session);
	}

	@Test
	void rejectsAPlaceWithoutSignIn() throws Exception {
		mockMvc.perform(post("/api/places")
						.with(csrf())
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(place("Padaria Central", "FOOD_AND_DRINK", 43.41, -3.44))))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.detail").value("You need to log in"));

		assertEquals(0, countPlaces());
	}

	@Test
	void createsAPlaceForTheSignedInUserWithoutShowingTheUser() throws Exception {
		create(place("Padaria Central", "FOOD_AND_DRINK", 43.41, -3.44))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.name").value("Padaria Central"))
				.andExpect(jsonPath("$.category").value("FOOD_AND_DRINK"))
				.andExpect(jsonPath("$.latitude").value(43.41))
				.andExpect(jsonPath("$.longitude").value(-3.44))
				.andExpect(jsonPath("$.createdBy").doesNotExist())
				.andExpect(jsonPath("$.createdById").doesNotExist())
				.andExpect(jsonPath("$.email").doesNotExist());

		Long authorId = jdbcTemplate.queryForObject(
				"SELECT id FROM app_user WHERE email = ?", Long.class, EMAIL);
		Long savedAuthorId = jdbcTemplate.queryForObject(
				"SELECT created_by_id FROM place WHERE name = ?", Long.class, "Padaria Central");

		assertEquals(authorId, savedAuthorId);
	}

	@Test
	void ignoresAnAuthorSentInTheBody() throws Exception {
		Map<String, Object> body = place("Padaria Central", "FOOD_AND_DRINK", 43.41, -3.44);
		body.put("createdById", 999);

		create(body).andExpect(status().isCreated());

		Long authorId = jdbcTemplate.queryForObject(
				"SELECT id FROM app_user WHERE email = ?", Long.class, EMAIL);
		Long savedAuthorId = jdbcTemplate.queryForObject(
				"SELECT created_by_id FROM place WHERE name = ?", Long.class, "Padaria Central");

		assertEquals(authorId, savedAuthorId);
	}

	@Test
	void savesEachPlaceWithTheUserOfItsOwnSession() throws Exception {
		MockHttpSession joaoSession = signInAs("Joao", "joao@example.com");

		mockMvc.perform(post("/api/places")
						.session(joaoSession)
						.with(csrf())
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(place("Livraria do Joao", "EDUCATION", 43.41, -3.44))))
				.andExpect(status().isCreated());
		create(place("Padaria da Maria", "FOOD_AND_DRINK", 43.42, -3.45))
				.andExpect(status().isCreated());

		assertEquals(userId("joao@example.com"), authorOf("Livraria do Joao"));
		assertEquals(userId(EMAIL), authorOf("Padaria da Maria"));
	}

	@ParameterizedTest
	@EnumSource(PlaceCategory.class)
	void acceptsEveryCategoryOfTheList(PlaceCategory category) throws Exception {
		create(place("Lugar", category.name(), 43.41, -3.44))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.category").value(category.name()));
	}

	@ParameterizedTest
	@MethodSource("limitsThatAreAccepted")
	void acceptsValuesExactlyOnTheLimits(String name, double latitude, double longitude) throws Exception {
		create(place(name, "OTHER", latitude, longitude)).andExpect(status().isCreated());
	}

	static Stream<Arguments> limitsThatAreAccepted() {
		return Stream.of(
				Arguments.of("n".repeat(150), 0.0, 0.0),
				Arguments.of("Norte", 90.0, 180.0),
				Arguments.of("Sul", -90.0, -180.0));
	}

	@ParameterizedTest
	@MethodSource("invalidPlaces")
	void rejectsInvalidPlacesWithTheWrongField(Map<String, Object> body, String field) throws Exception {
		create(body)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.length()").value(1))
				.andExpect(jsonPath("$.errors[0].field").value(field));

		assertEquals(0, countPlaces());
	}

	static Stream<Arguments> invalidPlaces() {
		return Stream.of(
				Arguments.of(place("Lugar", "OTHER", 200.0, 0.0), "latitude"),
				Arguments.of(place("Lugar", "OTHER", 90.1, 0.0), "latitude"),
				Arguments.of(place("Lugar", "OTHER", -90.1, 0.0), "latitude"),
				Arguments.of(place("Lugar", "OTHER", 0.0, 180.1), "longitude"),
				Arguments.of(place("Lugar", "OTHER", 0.0, -181.0), "longitude"),
				Arguments.of(place("Lugar", "OTHER", null, 0.0), "latitude"),
				Arguments.of(place("Lugar", "OTHER", 0.0, null), "longitude"),
				Arguments.of(place("Lugar", null, 0.0, 0.0), "category"),
				Arguments.of(place(null, "OTHER", 0.0, 0.0), "name"),
				Arguments.of(place("", "OTHER", 0.0, 0.0), "name"),
				Arguments.of(place("   ", "OTHER", 0.0, 0.0), "name"),
				Arguments.of(place("n".repeat(151), "OTHER", 0.0, 0.0), "name"),
				Arguments.of(place("Padaria\u0000", "OTHER", 0.0, 0.0), "name"));
	}

	@ParameterizedTest
	@ValueSource(strings = {"latitude", "longitude"})
	void rejectsCoordinatesWithTooManyDecimals(String field) throws Exception {
		Map<String, Object> body = place("Lugar", "OTHER", 43.41, -3.44);
		body.put(field, "1e-20000");

		create(body)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.length()").value(1))
				.andExpect(jsonPath("$.errors[0].field").value(field));

		assertEquals(0, countPlaces());
	}

	@Test
	void acceptsTheDecimalsThatABrowserSends() throws Exception {
		create(place("Lugar", "OTHER", 43.412345678901234, -3.4412345678901234))
				.andExpect(status().isCreated());
	}

	@Test
	void reportsEveryInvalidFieldAtOnce() throws Exception {
		create(place("", null, 200.0, -181.0))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.length()").value(4));
	}

	@Test
	void rejectsACategoryOutsideTheList() throws Exception {
		create(place("Lugar", "XYZ", 43.41, -3.44))
				.andExpect(status().isBadRequest());

		assertEquals(0, countPlaces());
	}

	@Test
	void listsNoPlacesAsAnEmptyListWithoutSignIn() throws Exception {
		mockMvc.perform(get("/api/places"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isArray())
				.andExpect(jsonPath("$").isEmpty());
	}

	@Test
	void listsPlacesInTheOrderTheyWereRegisteredWithoutShowingTheAuthor() throws Exception {
		create(place("Padaria Central", "FOOD_AND_DRINK", 43.41, -3.44)).andExpect(status().isCreated());
		create(place("Biblioteca", "EDUCATION", 43.42, -3.45)).andExpect(status().isCreated());

		mockMvc.perform(get("/api/places"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].id").isNumber())
				.andExpect(jsonPath("$[0].name").value("Padaria Central"))
				.andExpect(jsonPath("$[0].category").value("FOOD_AND_DRINK"))
				.andExpect(jsonPath("$[0].latitude").value(43.41))
				.andExpect(jsonPath("$[0].longitude").value(-3.44))
				.andExpect(jsonPath("$[1].name").value("Biblioteca"))
				.andExpect(jsonPath("$[0].createdBy").doesNotExist())
				.andExpect(jsonPath("$[0].createdById").doesNotExist())
				.andExpect(jsonPath("$[0].email").doesNotExist());
	}

	@Test
	void listsAtMost500PlacesKeepingTheOldestOnes() throws Exception {
		jdbcTemplate.update("""
				INSERT INTO place (name, category, latitude, longitude, created_by_id)
				SELECT 'Lugar ' || n, 'OTHER', 43.41, -3.44, ? FROM generate_series(1, 501) AS n ORDER BY n
				""", userId(EMAIL));

		mockMvc.perform(get("/api/places"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(500))
				.andExpect(jsonPath("$[0].name").value("Lugar 1"))
				.andExpect(jsonPath("$[499].name").value("Lugar 500"));
	}

	private MockHttpSession signInAs(String name, String email) throws Exception {
		mockMvc.perform(post("/api/auth/register")
						.with(csrf())
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(Map.of("name", name, "email", email, "password", PASSWORD))))
				.andExpect(status().isCreated());

		MvcResult result = mockMvc.perform(post("/api/auth/login")
						.with(csrf())
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(Map.of("email", email, "password", PASSWORD))))
				.andExpect(status().isOk())
				.andReturn();

		return (MockHttpSession) result.getRequest().getSession(false);
	}

	private Long userId(String email) {
		return jdbcTemplate.queryForObject("SELECT id FROM app_user WHERE email = ?", Long.class, email);
	}

	private Long authorOf(String placeName) {
		return jdbcTemplate.queryForObject("SELECT created_by_id FROM place WHERE name = ?", Long.class, placeName);
	}

	private ResultActions create(Map<String, Object> body) throws Exception {
		return mockMvc.perform(post("/api/places")
				.session(session)
				.with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content(json(body)));
	}

	private static Map<String, Object> place(String name, String category, Double latitude, Double longitude) {
		Map<String, Object> body = new LinkedHashMap<>();
		putIfPresent(body, "name", name);
		putIfPresent(body, "category", category);
		putIfPresent(body, "latitude", latitude);
		putIfPresent(body, "longitude", longitude);
		return body;
	}

	private static void putIfPresent(Map<String, Object> body, String key, Object value) {
		if (value != null) {
			body.put(key, value);
		}
	}

	private Integer countPlaces() {
		return jdbcTemplate.queryForObject("SELECT count(*) FROM place", Integer.class);
	}

	private String json(Map<String, ?> body) {
		return jsonMapper.writeValueAsString(body);
	}
}
