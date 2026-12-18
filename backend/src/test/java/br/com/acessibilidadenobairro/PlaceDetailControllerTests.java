package br.com.acessibilidadenobairro;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PlaceDetailControllerTests {

	private static final String PASSWORD = "segredo123";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	private Long authorId;

	private Long placeId;

	@BeforeEach
	void insertAnAuthorAndAPlace() {
		authorId = insertUser("Autora", "autora@example.com");
		placeId = insertPlace("Padaria Central");
	}

	@Test
	void showsTheDetailWithoutSignIn() throws Exception {
		mockMvc.perform(get("/api/places/{id}", placeId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(placeId))
				.andExpect(jsonPath("$.name").value("Padaria Central"))
				.andExpect(jsonPath("$.category").value("OTHER"))
				.andExpect(jsonPath("$.latitude").value(43.41))
				.andExpect(jsonPath("$.longitude").value(-3.44));
	}

	@Test
	void answersNotFoundForAPlaceThatDoesNotExist() throws Exception {
		mockMvc.perform(get("/api/places/{id}", 999999L))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.detail").value("Place not found"));
	}

	@Test
	void returnsZeroAnswersAndNoPercentageForAPlaceWithoutAssessments() throws Exception {
		mockMvc.perform(get("/api/places/{id}", placeId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.summary.entrance.answers").value(0))
				.andExpect(jsonPath("$.summary.entrance.percentage").value(nullValue()))
				.andExpect(jsonPath("$.summary.restroom.answers").value(0))
				.andExpect(jsonPath("$.summary.restroom.percentage").value(nullValue()))
				.andExpect(jsonPath("$.summary.circulation.answers").value(0))
				.andExpect(jsonPath("$.summary.circulation.percentage").value(nullValue()))
				.andExpect(jsonPath("$.assessments").isEmpty());
	}

	@Test
	void summarizesEachCriterionLeavingDontKnowOut() throws Exception {
		// entrance: 3 yes, 1 partial, 1 no, 1 don't know -> 70% of 5 answers
		// restroom: only don't know -> no answers, no percentage
		// circulation: everybody said no -> 0% (different from "no information")
		assessAs("a@example.com", "YES", "UNKNOWN", "NO", 1);
		assessAs("b@example.com", "YES", "UNKNOWN", "NO", 2);
		assessAs("c@example.com", "YES", "UNKNOWN", "NO", 3);
		assessAs("d@example.com", "PARTIAL", "UNKNOWN", "NO", 4);
		assessAs("e@example.com", "NO", "UNKNOWN", "NO", 5);
		assessAs("f@example.com", "UNKNOWN", "UNKNOWN", "UNKNOWN", 6);

		mockMvc.perform(get("/api/places/{id}", placeId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.summary.entrance.answers").value(5))
				.andExpect(jsonPath("$.summary.entrance.percentage").value(70.0))
				.andExpect(jsonPath("$.summary.restroom.answers").value(0))
				.andExpect(jsonPath("$.summary.restroom.percentage").value(nullValue()))
				.andExpect(jsonPath("$.summary.circulation.answers").value(5))
				.andExpect(jsonPath("$.summary.circulation.percentage").value(0.0));
	}

	@Test
	void listsAssessmentsFromTheNewestVisitToTheOldestWithTheirFields() throws Exception {
		assessAs("old@example.com", "NO", "NO", "NO", 10);
		assessAs("new@example.com", "YES", "PARTIAL", "UNKNOWN", 1);

		mockMvc.perform(get("/api/places/{id}", placeId))
				.andExpect(jsonPath("$.assessments.length()").value(2))
				.andExpect(jsonPath("$.assessments[0].id").isNumber())
				.andExpect(jsonPath("$.assessments[0].entrance").value("YES"))
				.andExpect(jsonPath("$.assessments[0].restroom").value("PARTIAL"))
				.andExpect(jsonPath("$.assessments[0].circulation").value("UNKNOWN"))
				.andExpect(jsonPath("$.assessments[0].comment").value("Comentario"))
				.andExpect(jsonPath("$.assessments[0].visitDate").value(LocalDate.now().minusDays(1).toString()))
				.andExpect(jsonPath("$.assessments[1].visitDate").value(LocalDate.now().minusDays(10).toString()));
	}

	@Test
	void capsTheListButSummarizesEveryAssessment() throws Exception {
		jdbcTemplate.update("""
				INSERT INTO app_user (name, email, password_hash)
				SELECT 'Pessoa ' || n, 'pessoa' || n || '@example.com', 'x' FROM generate_series(1, 55) AS n
				""");
		jdbcTemplate.update("""
				INSERT INTO assessment (user_id, place_id, entrance, restroom, circulation, visit_date)
				SELECT u.id, ?, 'YES', 'YES', 'YES', CURRENT_DATE - (row_number() OVER (ORDER BY u.id))::int
				FROM app_user u WHERE u.email LIKE 'pessoa%@example.com'
				""", placeId);

		mockMvc.perform(get("/api/places/{id}", placeId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assessments.length()").value(50))
				.andExpect(jsonPath("$.assessments[0].visitDate").value(LocalDate.now().minusDays(1).toString()))
				.andExpect(jsonPath("$.assessments[49].visitDate").value(LocalDate.now().minusDays(50).toString()))
				.andExpect(jsonPath("$.summary.entrance.answers").value(55));
	}

	@Test
	void marksOnlyTheAssessmentOfTheSignedInUser() throws Exception {
		assessAs("other@example.com", "NO", "NO", "NO", 3);
		MockHttpSession maria = signInAs("Maria", "maria@example.com");
		mockMvc.perform(post("/api/places/{id}/assessments", placeId)
						.session(maria)
						.with(csrf())
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("entrance", "YES", "restroom", "YES",
								"circulation", "YES", "visitDate", LocalDate.now().toString()))))
				.andExpect(status().isCreated());

		mockMvc.perform(get("/api/places/{id}", placeId).session(maria))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assessments.length()").value(2))
				.andExpect(jsonPath("$.assessments[0].mine").value(true))
				.andExpect(jsonPath("$.assessments[1].mine").value(false));
	}

	@Test
	void marksNoAssessmentWhenTheSignedInUserDidNotAssessThePlace() throws Exception {
		assessAs("other@example.com", "NO", "NO", "NO", 3);
		MockHttpSession maria = signInAs("Maria", "maria@example.com");

		mockMvc.perform(get("/api/places/{id}", placeId).session(maria))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assessments.length()").value(1))
				.andExpect(jsonPath("$.assessments[*].mine", everyItem(is(false))));
	}

	@Test
	void marksNoAssessmentWithoutSignIn() throws Exception {
		assessAs("a@example.com", "YES", "YES", "YES", 1);
		assessAs("b@example.com", "NO", "NO", "NO", 2);

		mockMvc.perform(get("/api/places/{id}", placeId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assessments.length()").value(2))
				.andExpect(jsonPath("$.assessments[*].mine", everyItem(is(false))));
	}

	@Test
	void doesNotExposeWhoAssessedOrWhoRegisteredThePlace() throws Exception {
		assessAs("secret@example.com", "YES", "YES", "YES", 1);

		mockMvc.perform(get("/api/places/{id}", placeId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assessments[0].user").doesNotExist())
				.andExpect(jsonPath("$.assessments[0].userId").doesNotExist())
				.andExpect(jsonPath("$.assessments[0].email").doesNotExist())
				.andExpect(jsonPath("$.assessments[0].name").doesNotExist())
				.andExpect(jsonPath("$.createdBy").doesNotExist())
				.andExpect(jsonPath("$.createdById").doesNotExist())
				.andExpect(content().string(not(containsString("example.com"))))
				.andExpect(content().string(not(containsString("Pessoa"))))
				.andExpect(content().string(not(containsString("Autora"))));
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

	private Long insertUser(String name, String email) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO app_user (name, email, password_hash) VALUES (?, ?, 'x') RETURNING id
				""", Long.class, name, email);
	}

	private Long insertPlace(String name) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO place (name, category, latitude, longitude, created_by_id)
				VALUES (?, 'OTHER', 43.41, -3.44, ?) RETURNING id
				""", Long.class, name, authorId);
	}

	private void assessAs(String email, String entrance, String restroom, String circulation, int daysAgo) {
		Long userId = insertUser("Pessoa " + email, email);
		jdbcTemplate.update("""
				INSERT INTO assessment (user_id, place_id, entrance, restroom, circulation, comment, visit_date)
				VALUES (?, ?, ?, ?, ?, 'Comentario', ?)
				""", userId, placeId, entrance, restroom, circulation, LocalDate.now().minusDays(daysAgo));
	}
}
