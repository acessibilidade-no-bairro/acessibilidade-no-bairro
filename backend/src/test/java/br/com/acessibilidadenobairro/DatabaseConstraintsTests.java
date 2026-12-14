package br.com.acessibilidadenobairro;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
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

	@ParameterizedTest
	@CsvSource({
			"app_user, name",
			"app_user, email",
			"app_user, password_hash",
			"place, name",
			"place, category",
			"place, latitude",
			"place, longitude",
			"place, created_by_id",
			"assessment, user_id",
			"assessment, place_id",
			"assessment, entrance",
			"assessment, restroom",
			"assessment, circulation",
			"assessment, visit_date"
	})
	void rejectsNullRequiredFields(String table, String column) {
		assertThrows(DataIntegrityViolationException.class,
				() -> insertWithNullRequiredField(table, column));
	}

	@Test
	void rejectsPlaceWithNonexistentCreator() {
		assertThrows(DataIntegrityViolationException.class,
				() -> insertPlace(1, 999));
	}

	@Test
	void rejectsAssessmentWithNonexistentUser() {
		insertUser(1, "User", "person@example.com");
		insertPlace(1, 1);

		assertThrows(DataIntegrityViolationException.class,
				() -> insertAssessment(1, 999, 1, "YES"));
	}

	@Test
	void rejectsAssessmentWithNonexistentPlace() {
		insertUser(1, "User", "person@example.com");

		assertThrows(DataIntegrityViolationException.class,
				() -> insertAssessment(1, 1, 999, "YES"));
	}

	@Test
	void acceptsLatitudeAndLongitudeAtBothBoundaries() {
		insertUser(1, "User", "person@example.com");

		assertDoesNotThrow(() -> insertPlace(1, 1, -90.0, -180.0));
		assertDoesNotThrow(() -> insertPlace(2, 1, 90.0, 180.0));
	}

	@Test
	void acceptsCommentsOf500CharactersAndNullComments() {
		insertUser(1, "First User", "first@example.com");
		insertUser(2, "Second User", "second@example.com");
		insertPlace(1, 1);
		insertPlace(2, 2);

		assertDoesNotThrow(() -> insertAssessmentWithComment(1, 1, 1, "x".repeat(500)));
		assertDoesNotThrow(() -> insertAssessmentWithComment(2, 2, 2, null));
	}

	private void insertWithNullRequiredField(String table, String column) {
		switch (table) {
			case "app_user" -> jdbcTemplate.update(
					"INSERT INTO app_user (id, name, email, password_hash) VALUES (?, ?, ?, ?)",
					1,
					nullIfColumn(column, "name", "User"),
					nullIfColumn(column, "email", "person@example.com"),
					nullIfColumn(column, "password_hash", "hash"));
			case "place" -> {
				insertUser(1, "User", "person@example.com");
				jdbcTemplate.update(
						"INSERT INTO place (id, name, category, latitude, longitude, created_by_id) "
								+ "VALUES (?, ?, ?, ?, ?, ?)",
						1,
						nullIfColumn(column, "name", "Place"),
						nullIfColumn(column, "category", "Cafe"),
						nullIfColumn(column, "latitude", 0.0),
						nullIfColumn(column, "longitude", 0.0),
						nullIfColumn(column, "created_by_id", 1L));
			}
			case "assessment" -> {
				insertUser(1, "User", "person@example.com");
				insertPlace(1, 1);
				jdbcTemplate.update(
						"INSERT INTO assessment "
								+ "(id, user_id, place_id, entrance, restroom, circulation, visit_date) "
								+ "VALUES (?, ?, ?, ?, ?, ?, ?)",
						1,
						nullIfColumn(column, "user_id", 1L),
						nullIfColumn(column, "place_id", 1L),
						nullIfColumn(column, "entrance", "YES"),
						nullIfColumn(column, "restroom", "YES"),
						nullIfColumn(column, "circulation", "YES"),
						nullIfColumn(column, "visit_date", Date.valueOf(LocalDate.now())));
			}
			default -> throw new IllegalArgumentException("Unexpected table: " + table);
		}
	}

	private Object nullIfColumn(String column, String field, Object value) {
		return column.equals(field) ? null : value;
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

	private void insertAssessmentWithComment(long id, long userId, long placeId, String comment) {
		jdbcTemplate.update(
				"INSERT INTO assessment "
						+ "(id, user_id, place_id, entrance, restroom, circulation, comment, visit_date) "
						+ "VALUES (?, ?, ?, ?, ?, ?, ?, CURRENT_DATE)",
				id, userId, placeId, "YES", "YES", "YES", comment);
	}
}
