package br.com.acessibilidadenobairro;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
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

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Proof with Hibernate statistics that the place detail does not trigger an N+1:
 * the authors of the assessments are lazy proxies, and comparing their ids does not load them.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureMockMvc
@Transactional
class PlaceDetailQueryCountTests {

	private static final int ASSESSMENTS = 5;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private EntityManagerFactory entityManagerFactory;

	private Long placeId;

	@BeforeEach
	void insertAPlaceWithAssessmentsOfDifferentUsers() {
		Long authorId = insertUser("autora@example.com");
		placeId = jdbcTemplate.queryForObject("""
				INSERT INTO place (name, category, latitude, longitude, created_by_id)
				VALUES ('Padaria Central', 'OTHER', 43.41, -3.44, ?) RETURNING id
				""", Long.class, authorId);
		for (int i = 1; i <= ASSESSMENTS; i++) {
			jdbcTemplate.update("""
					INSERT INTO assessment (user_id, place_id, entrance, restroom, circulation, visit_date)
					VALUES (?, ?, 'YES', 'NO', 'PARTIAL', ?)
					""", insertUser("pessoa" + i + "@example.com"), placeId, LocalDate.now().minusDays(i));
		}
	}

	@Test
	void showsTheDetailWithFixedQueriesAndWithoutLoadingAnyUser() throws Exception {
		Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		statistics.clear();

		mockMvc.perform(get("/api/places/{id}", placeId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assessments.length()").value(ASSESSMENTS));

		// place by id + 3 counts (one per criterion) + the list of assessments
		assertEquals(5, statistics.getPrepareStatementCount());
		assertEquals(0, statistics.getEntityStatistics("br.com.acessibilidadenobairro.user.AppUser").getLoadCount());
		assertEquals(ASSESSMENTS, statistics.getEntityStatistics("br.com.acessibilidadenobairro.assessment.Assessment").getLoadCount());
	}

	@Test
	void comparingTheAuthorIdsForASignedInUserDoesNotLoadTheAuthors() throws Exception {
		MockHttpSession maria = signInAs("maria@example.com");
		Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		statistics.clear();

		mockMvc.perform(get("/api/places/{id}", placeId).session(maria))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assessments.length()").value(ASSESSMENTS));

		// the same 5 queries + the lookup of the signed in user; if the authors were loaded, there would be 5 more
		assertEquals(6, statistics.getPrepareStatementCount());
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

	private Long insertUser(String email) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO app_user (name, email, password_hash) VALUES ('Pessoa', ?, 'x') RETURNING id
				""", Long.class, email);
	}
}
