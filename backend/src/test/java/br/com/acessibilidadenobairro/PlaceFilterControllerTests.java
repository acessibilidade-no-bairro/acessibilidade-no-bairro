package br.com.acessibilidadenobairro;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

import java.time.LocalDate;

import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The filters of {@code GET /api/places}. The rule of the criteria is in PRODUCT.md, "Summary Rule". */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureMockMvc
@Transactional
class PlaceFilterControllerTests {

	private static final String MARIA = "maria@example.com";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private EntityManagerFactory entityManagerFactory;

	private Long ana;

	private Long bia;

	@BeforeEach
	void insertTwoUsers() {
		ana = insertUser("ana@example.com");
		bia = insertUser("bia@example.com");
	}

	@Test
	void filtersByCategory() throws Exception {
		insertPlace("Farmacia", "HEALTH");
		insertPlace("Escola", "EDUCATION");
		insertPlace("Hospital", "HEALTH");

		expectNames(list("?category=HEALTH"), "Farmacia", "Hospital");
	}

	@ParameterizedTest
	@CsvSource({
			"ENTRANCE, So entrada",
			"RESTROOM, So banheiro",
			"CIRCULATION, So circulacao"})
	void filtersByEachCriterionWithoutMixingThem(String criterion, String expected) throws Exception {
		assess(ana, insertPlace("So entrada", "OTHER"), "YES", "NO", "NO");
		assess(ana, insertPlace("So banheiro", "OTHER"), "NO", "YES", "NO");
		assess(ana, insertPlace("So circulacao", "OTHER"), "NO", "NO", "YES");

		expectNames(list("?criterion=" + criterion), expected);
	}

	@Test
	void requiresEveryCriterionWhenThereIsMoreThanOne() throws Exception {
		assess(ana, insertPlace("So entrada", "OTHER"), "YES", "NO", "YES");
		assess(ana, insertPlace("So banheiro", "OTHER"), "NO", "YES", "YES");
		assess(ana, insertPlace("Os dois", "OTHER"), "YES", "YES", "NO");

		expectNames(list("?criterion=ENTRANCE&criterion=RESTROOM"), "Os dois");
	}

	@Test
	void combinesCategoryAndCriterion() throws Exception {
		assess(ana, insertPlace("Farmacia acessivel", "HEALTH"), "YES", "NO", "NO");
		assess(ana, insertPlace("Farmacia com degrau", "HEALTH"), "NO", "NO", "NO");
		assess(ana, insertPlace("Escola acessivel", "EDUCATION"), "YES", "NO", "NO");

		expectNames(list("?category=HEALTH&criterion=ENTRANCE"), "Farmacia acessivel");
	}

	@Test
	void answersAnEmptyListWhenNoPlacePasses() throws Exception {
		assess(ana, insertPlace("Farmacia com degrau", "HEALTH"), "NO", "NO", "NO");

		list("?category=TRANSPORT").andExpect(jsonPath("$").isArray()).andExpect(jsonPath("$").isEmpty());
		list("?category=HEALTH&criterion=ENTRANCE").andExpect(jsonPath("$").isArray()).andExpect(jsonPath("$").isEmpty());
	}

	@Test
	void requiresMoreThanHalfAndLeavesDontKnowOut() throws Exception {
		insertPlace("Sem avaliacao", "OTHER");
		assessEntrance("So nao sei", "UNKNOWN", "UNKNOWN");
		assessEntrance("Exatos 50 com sim e nao", "YES", "NO");
		assessEntrance("Exatos 50 com parcial", "PARTIAL", "PARTIAL");
		assessEntrance("75 por cento", "YES", "PARTIAL");
		assessEntrance("Sim e nao sei", "YES", "UNKNOWN");

		expectNames(list("?criterion=ENTRANCE"), "75 por cento", "Sim e nao sei");
	}

	@ParameterizedTest
	@ValueSource(strings = {"ENTRANCE", "RESTROOM", "CIRCULATION"})
	void averagesOnlyTheAnswersOfTheCriterionAsked(String criterion) throws Exception {
		Long half = insertPlace("Exatos 50", "OTHER");
		assessOne(ana, half, criterion, "YES", "NO");
		assessOne(bia, half, criterion, "NO", "PARTIAL");
		Long above = insertPlace("75 por cento", "OTHER");
		assessOne(ana, above, criterion, "YES", "NO");
		assessOne(bia, above, criterion, "PARTIAL", "NO");

		expectNames(list("?criterion=" + criterion), "75 por cento");
	}

	@ParameterizedTest
	@ValueSource(strings = {"ENTRANCE", "RESTROOM", "CIRCULATION"})
	void usesTheAnswerOfTheSignedInUserInsteadOfTheAverage(String criterion) throws Exception {
		MockHttpSession maria = signInAs(MARIA);
		// the others: 100%, so without her answer every one of these places passes.
		// her answers to the other two criteria are the opposite, to catch a mix of columns
		assessedByMaria("Maria disse sim", criterion, "YES", "NO");
		assessedByMaria("Maria disse parcial", criterion, "PARTIAL", "YES");
		assessedByMaria("Maria disse nao", criterion, "NO", "YES");
		assessedByMaria("Maria disse nao sei", criterion, "UNKNOWN", "NO");
		assess(ana, insertPlace("Maria nao avaliou", "OTHER"), "YES", "YES", "YES");

		expectNames(list("?criterion=" + criterion, maria),
				"Maria disse sim", "Maria disse nao sei", "Maria nao avaliou");
		expectNames(list("?criterion=" + criterion),
				"Maria disse sim", "Maria disse parcial", "Maria disse nao", "Maria disse nao sei", "Maria nao avaliou");
	}

	@Test
	void showsAPlaceTheSignedInUserApprovedEvenWhenTheAverageDoesNotPass() throws Exception {
		MockHttpSession maria = signInAs(MARIA);
		Long place = insertPlace("Padaria", "OTHER");
		assess(ana, place, "NO", "NO", "NO");
		assess(bia, place, "NO", "NO", "NO");
		assess(userId(MARIA), place, "YES", "YES", "YES");

		expectNames(list("?criterion=ENTRANCE", maria), "Padaria");
		list("?criterion=ENTRANCE").andExpect(jsonPath("$").isEmpty());
	}

	@Test
	void filtersBeforeCuttingTheListAt500() throws Exception {
		jdbcTemplate.update("""
				INSERT INTO place (name, category, latitude, longitude, created_by_id)
				SELECT 'Lugar ' || n, 'OTHER', 43.41, -3.44, ? FROM generate_series(1, 500) AS n ORDER BY n
				""", ana);
		assess(ana, insertPlace("Lugar 501", "HEALTH"), "YES", "YES", "YES");

		expectNames(list("?category=HEALTH"), "Lugar 501");
		expectNames(list("?criterion=ENTRANCE"), "Lugar 501");
	}

	@ParameterizedTest
	@CsvSource({
			"?category=XYZ, category",
			"?criterion=XYZ, criterion",
			"?criterion=ENTRANCE&criterion=XYZ, criterion"})
	void rejectsAValueOutsideTheListWithTheWrongField(String query, String field) throws Exception {
		mockMvc.perform(get("/api/places" + query))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.length()").value(1))
				.andExpect(jsonPath("$.errors[0].field").value(field));
	}

	@ParameterizedTest
	@ValueSource(strings = {"", "?category=", "?criterion="})
	void ignoresAnAbsentOrEmptyFilter(String query) throws Exception {
		insertPlace("Farmacia", "HEALTH");
		insertPlace("Escola", "EDUCATION");

		expectNames(list(query), "Farmacia", "Escola");
	}

	@Test
	void filtersWithOneQueryNoMatterHowManyPlacesThereAre() throws Exception {
		MockHttpSession maria = signInAs(MARIA);
		for (int i = 1; i <= 5; i++) {
			assess(ana, insertPlace("Lugar " + i, "OTHER"), "YES", "YES", "YES");
		}
		String allFilters = "?category=OTHER&criterion=ENTRANCE&criterion=RESTROOM&criterion=CIRCULATION";
		Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();

		statistics.clear();
		list(allFilters).andExpect(jsonPath("$.length()").value(5));
		assertEquals(1, statistics.getPrepareStatementCount());

		// the same query + the lookup of the signed in user
		statistics.clear();
		list(allFilters, maria).andExpect(jsonPath("$.length()").value(5));
		assertEquals(2, statistics.getPrepareStatementCount());
	}

	private ResultActions list(String query) throws Exception {
		return mockMvc.perform(get("/api/places" + query)).andExpect(status().isOk());
	}

	private ResultActions list(String query, MockHttpSession session) throws Exception {
		return mockMvc.perform(get("/api/places" + query).session(session)).andExpect(status().isOk());
	}

	private static void expectNames(ResultActions result, String... names) throws Exception {
		result.andExpect(jsonPath("$[*].name", contains(names)));
	}

	private void assessEntrance(String placeName, String anaAnswer, String biaAnswer) {
		Long place = insertPlace(placeName, "OTHER");
		assess(ana, place, anaAnswer, "NO", "NO");
		assess(bia, place, biaAnswer, "NO", "NO");
	}

	private void assessedByMaria(String placeName, String criterion, String answer, String otherAnswers) {
		Long place = insertPlace(placeName, "OTHER");
		assess(ana, place, "YES", "YES", "YES");
		assess(bia, place, "YES", "YES", "YES");
		assessOne(userId(MARIA), place, criterion, answer, otherAnswers);
	}

	private void assessOne(Long userId, Long placeId, String criterion, String answer, String otherAnswers) {
		assess(userId, placeId,
				criterion.equals("ENTRANCE") ? answer : otherAnswers,
				criterion.equals("RESTROOM") ? answer : otherAnswers,
				criterion.equals("CIRCULATION") ? answer : otherAnswers);
	}

	private void assess(Long userId, Long placeId, String entrance, String restroom, String circulation) {
		jdbcTemplate.update("""
				INSERT INTO assessment (user_id, place_id, entrance, restroom, circulation, visit_date)
				VALUES (?, ?, ?, ?, ?, ?)
				""", userId, placeId, entrance, restroom, circulation, LocalDate.of(2026, 12, 1));
	}

	private Long insertPlace(String name, String category) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO place (name, category, latitude, longitude, created_by_id)
				VALUES (?, ?, 43.41, -3.44, ?) RETURNING id
				""", Long.class, name, category, ana);
	}

	private Long insertUser(String email) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO app_user (name, email, password_hash) VALUES ('Pessoa', ?, 'x') RETURNING id
				""", Long.class, email);
	}

	private Long userId(String email) {
		return jdbcTemplate.queryForObject("SELECT id FROM app_user WHERE email = ?", Long.class, email);
	}

	private MockHttpSession signInAs(String email) throws Exception {
		String credentials = "{\"name\":\"Maria\",\"email\":\"" + email + "\",\"password\":\"segredo123\"}";
		mockMvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(credentials))
				.andExpect(status().isCreated());
		return (MockHttpSession) mockMvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"" + email + "\",\"password\":\"segredo123\"}"))
				.andExpect(status().isOk())
				.andReturn().getRequest().getSession(false);
	}
}
