package br.com.acessibilidadenobairro;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AssessmentControllerTests {

	private static final String PASSWORD = "segredo123";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	private MockHttpSession session;

	private Long placeId;

	@BeforeEach
	void signInAndRegisterAPlace() throws Exception {
		session = signInAs("Maria", "maria@example.com");
		placeId = insertPlace("Padaria Central", "maria@example.com");
	}

	@Test
	void rejectsAnAssessmentWithoutSignIn() throws Exception {
		mockMvc.perform(post("/api/places/{placeId}/assessments", placeId)
						.with(csrf())
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(validBody())))
				.andExpect(status().isUnauthorized());

		assertEquals(0, countAssessments());
	}

	@Test
	void savesTheAssessmentOfTheSignedInUserWithoutShowingTheUser() throws Exception {
		Map<String, Object> body = validBody();
		body.put("userId", 999);

		assess(session, placeId, body)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.entrance").value("YES"))
				.andExpect(jsonPath("$.restroom").value("NO"))
				.andExpect(jsonPath("$.circulation").value("PARTIAL"))
				.andExpect(jsonPath("$.comment").value("Rampa na porta"))
				.andExpect(jsonPath("$.visitDate").value(LocalDate.now().toString()))
				.andExpect(jsonPath("$.user").doesNotExist())
				.andExpect(jsonPath("$.userId").doesNotExist())
				.andExpect(jsonPath("$.email").doesNotExist());

		Map<String, Object> saved = jdbcTemplate.queryForMap("SELECT * FROM assessment");
		assertEquals(userId("maria@example.com"), saved.get("user_id"));
		assertEquals(placeId, saved.get("place_id"));
		assertEquals("YES", saved.get("entrance"));
		assertEquals("NO", saved.get("restroom"));
		assertEquals("PARTIAL", saved.get("circulation"));
	}

	@Test
	void rejectsASecondAssessmentOfTheSamePlace() throws Exception {
		assess(session, placeId, validBody()).andExpect(status().isCreated());

		assess(session, placeId, validBody()).andExpect(status().isConflict());

		assertEquals(1, countAssessments());
	}

	@Test
	void allowsOneAssessmentForEachUserAndPlace() throws Exception {
		MockHttpSession joao = signInAs("Joao", "joao@example.com");
		Long otherPlaceId = insertPlace("Biblioteca", "maria@example.com");

		assess(session, placeId, validBody()).andExpect(status().isCreated());
		assess(joao, placeId, validBody()).andExpect(status().isCreated());
		assess(session, otherPlaceId, validBody()).andExpect(status().isCreated());
	}

	@Test
	void answersNotFoundForAPlaceThatDoesNotExist() throws Exception {
		assess(session, 999999L, validBody())
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.detail").value("Place not found"));

		assertEquals(0, countAssessments());
	}

	@ParameterizedTest
	@MethodSource("acceptedDates")
	void acceptsVisitDatesInsideTheLimits(LocalDate date) throws Exception {
		assess(session, placeId, bodyWith("visitDate", date.toString()))
				.andExpect(status().isCreated());
	}

	static Stream<LocalDate> acceptedDates() {
		return Stream.of(LocalDate.of(2000, 1, 1), LocalDate.now(), LocalDate.now().plusDays(1));
	}

	@ParameterizedTest
	@MethodSource("rejectedDates")
	void rejectsVisitDatesOutsideTheLimits(LocalDate date) throws Exception {
		assess(session, placeId, bodyWith("visitDate", date.toString()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.length()").value(1))
				.andExpect(jsonPath("$.errors[0].field").value("visitDate"));

		assertEquals(0, countAssessments());
	}

	@Test
	void rejectsACommentWithTheNullCharacter() throws Exception {
		assess(session, placeId, bodyWith("comment", "Rampa\u0000"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.length()").value(1))
				.andExpect(jsonPath("$.errors[0].field").value("comment"));

		assertEquals(0, countAssessments());
	}

	@Test
	void acceptsACommentWithSeveralLines() throws Exception {
		assess(session, placeId, bodyWith("comment", "Rampa na porta\nBanheiro apertado"))
				.andExpect(status().isCreated());
	}

	@Test
	void answersInEnglishWhateverTheBrowserLanguage() throws Exception {
		mockMvc.perform(post("/api/places/{placeId}/assessments", placeId)
						.session(session)
						.with(csrf())
						.header("Accept-Language", "pt-BR")
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(bodyWith("entrance", null))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].message").value("must not be null"));
	}

	@Test
	void rejectsAnAssessmentWithoutCsrfToken() throws Exception {
		mockMvc.perform(post("/api/places/{placeId}/assessments", placeId)
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(validBody())))
				.andExpect(status().isForbidden());

		assertEquals(0, countAssessments());
	}

	static Stream<LocalDate> rejectedDates() {
		return Stream.of(LocalDate.of(1999, 12, 31), LocalDate.now().plusDays(2));
	}

	@ParameterizedTest
	@ValueSource(strings = {"entrance", "restroom", "circulation"})
	void rejectsAnswersOutsideTheList(String criterion) throws Exception {
		assess(session, placeId, bodyWith(criterion, "MAYBE")).andExpect(status().isBadRequest());
		assess(session, placeId, bodyWith(criterion, 0)).andExpect(status().isBadRequest());

		assertEquals(0, countAssessments());
	}

	@ParameterizedTest
	@ValueSource(strings = {"entrance", "restroom", "circulation", "visitDate"})
	void rejectsAMissingRequiredField(String field) throws Exception {
		assess(session, placeId, bodyWith(field, null))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.length()").value(1))
				.andExpect(jsonPath("$.errors[0].field").value(field));

		assertEquals(0, countAssessments());
	}

	@Test
	void acceptsACommentWith500Characters() throws Exception {
		assess(session, placeId, bodyWith("comment", "a".repeat(500))).andExpect(status().isCreated());
	}

	@Test
	void rejectsACommentWith501Characters() throws Exception {
		assess(session, placeId, bodyWith("comment", "a".repeat(501))).andExpect(status().isBadRequest());

		assertEquals(0, countAssessments());
	}

	@Test
	void acceptsAnAssessmentWithoutComment() throws Exception {
		assess(session, placeId, bodyWith("comment", null)).andExpect(status().isCreated());
	}

	private MockHttpSession signInAs(String name, String email) throws Exception {
		mockMvc.perform(post("/api/auth/register")
						.with(csrf())
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("name", name, "email", email, "password", PASSWORD))))
				.andExpect(status().isCreated());

		return (MockHttpSession) mockMvc.perform(post("/api/auth/login")
						.with(csrf())
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("email", email, "password", PASSWORD))))
				.andExpect(status().isOk())
				.andReturn()
				.getRequest()
				.getSession(false);
	}

	private ResultActions assess(MockHttpSession who, Long place, Map<String, Object> body) throws Exception {
		return mockMvc.perform(post("/api/places/{placeId}/assessments", place)
				.session(who)
				.with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content(jsonMapper.writeValueAsString(body)));
	}

	private static Map<String, Object> validBody() {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("entrance", "YES");
		body.put("restroom", "NO");
		body.put("circulation", "PARTIAL");
		body.put("comment", "Rampa na porta");
		body.put("visitDate", LocalDate.now().toString());
		return body;
	}

	private static Map<String, Object> bodyWith(String field, Object value) {
		Map<String, Object> body = validBody();
		body.put(field, value);
		return body;
	}

	private Long insertPlace(String name, String authorEmail) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO place (name, category, latitude, longitude, created_by_id)
				VALUES (?, 'OTHER', 43.41, -3.44, ?) RETURNING id
				""", Long.class, name, userId(authorEmail));
	}

	private Long userId(String email) {
		return jdbcTemplate.queryForObject("SELECT id FROM app_user WHERE email = ?", Long.class, email);
	}

	private Integer countAssessments() {
		return jdbcTemplate.queryForObject("SELECT count(*) FROM assessment", Integer.class);
	}
}
