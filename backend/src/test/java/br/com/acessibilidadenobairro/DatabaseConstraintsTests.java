package br.com.acessibilidadenobairro;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertThrows;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class DatabaseConstraintsTests {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void rejectsDuplicateEmailsRegardlessOfCase() {
		insertUser(1, "First User", "person@example.com");

		assertThrows(DataIntegrityViolationException.class,
				() -> insertUser(2, "Second User", "PERSON@example.com"));
	}

	@Test
	void rejectsMoreThanOneAssessmentPerUserAndPlace() {
		insertUser(1, "User", "person@example.com");
		insertPlace(1, 1);
		insertAssessment(1, 1, 1, "YES");

		assertThrows(DataIntegrityViolationException.class,
				() -> insertAssessment(2, 1, 1, "NO"));
	}

	@Test
	void rejectsAssessmentCriteriaOutsideTheAllowedValues() {
		insertUser(1, "User", "person@example.com");
		insertPlace(1, 1);

		assertThrows(DataIntegrityViolationException.class,
				() -> insertAssessment(1, 1, 1, "INVALID"));
	}

	@Test
	void rejectsCommentsLongerThan500Characters() {
		insertUser(1, "User", "person@example.com");
		insertPlace(1, 1);

		assertThrows(DataIntegrityViolationException.class,
				() -> jdbcTemplate.update(
						"INSERT INTO assessment "
								+ "(id, user_id, place_id, entrance, restroom, circulation, comment, visit_date) "
								+ "VALUES (?, ?, ?, ?, ?, ?, ?, CURRENT_DATE)",
						1, 1, 1, "YES", "YES", "YES", "x".repeat(501)));
	}

	@Test
	void rejectsLatitudeOutsideTheAllowedRange() {
		insertUser(1, "User", "person@example.com");

		assertThrows(DataIntegrityViolationException.class,
				() -> insertPlace(1, 1, 90.01, 0.0));
	}

	@Test
	void rejectsLongitudeOutsideTheAllowedRange() {
		insertUser(1, "User", "person@example.com");

		assertThrows(DataIntegrityViolationException.class,
				() -> insertPlace(1, 1, 0.0, -180.01));
	}

	private void insertUser(long id, String name, String email) {
		jdbcTemplate.update(
				"INSERT INTO app_user (id, name, email, password_hash) VALUES (?, ?, ?, ?)",
				id, name, email, "hash");
	}

	private void insertPlace(long id, long createdById) {
		insertPlace(id, createdById, 0.0, 0.0);
	}

	private void insertPlace(long id, long createdById, double latitude, double longitude) {
		jdbcTemplate.update(
				"INSERT INTO place (id, name, category, latitude, longitude, created_by_id) "
						+ "VALUES (?, ?, ?, ?, ?, ?)",
				id, "Place", "Cafe", latitude, longitude, createdById);
	}

	private void insertAssessment(long id, long userId, long placeId, String entrance) {
		jdbcTemplate.update(
				"INSERT INTO assessment "
						+ "(id, user_id, place_id, entrance, restroom, circulation, visit_date) "
						+ "VALUES (?, ?, ?, ?, ?, ?, CURRENT_DATE)",
				id, userId, placeId, entrance, "YES", "YES");
	}
}
