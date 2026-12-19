package br.com.acessibilidadenobairro.place;

import br.com.acessibilidadenobairro.assessment.Answer;
import br.com.acessibilidadenobairro.assessment.AnswerCount;
import br.com.acessibilidadenobairro.assessment.Assessment;
import br.com.acessibilidadenobairro.assessment.AssessmentRepository;
import br.com.acessibilidadenobairro.assessment.PlaceAssessmentResponse;
import br.com.acessibilidadenobairro.shared.exception.ResourceNotFoundException;
import br.com.acessibilidadenobairro.user.AppUser;
import br.com.acessibilidadenobairro.user.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Limit;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlaceServiceTest {

	private static final Long PLACE_ID = 1L;

	@Mock
	private PlaceRepository placeRepository;

	@Mock
	private AppUserRepository userRepository;

	@Mock
	private AssessmentRepository assessmentRepository;

	@InjectMocks
	private PlaceService service;

	@Test
	void answersNotFoundWithoutTouchingTheAssessmentsWhenThePlaceDoesNotExist() {
		when(placeRepository.findById(PLACE_ID)).thenReturn(Optional.empty());

		assertThrows(ResourceNotFoundException.class, () -> service.getDetail(PLACE_ID, null));

		verifyNoInteractions(assessmentRepository);
	}

	@Test
	void marksNoAssessmentAndDoesNotLookUpAnyUserWithoutEmail() {
		givenAPlaceWithAssessmentsOf(user(7L), user(8L));

		PlaceDetailResponse detail = service.getDetail(PLACE_ID, null);

		assertEquals(List.of(false, false), mineOf(detail));
		verifyNoInteractions(userRepository);
	}

	@Test
	void marksOnlyTheAssessmentOfTheSignedInUser() {
		AppUser maria = user(7L);
		AppUser joao = user(8L);
		givenAPlaceWithAssessmentsOf(joao, maria);
		when(userRepository.findByEmail("maria@example.com")).thenReturn(Optional.of(maria));

		PlaceDetailResponse detail = service.getDetail(PLACE_ID, "maria@example.com");

		assertEquals(List.of(false, true), mineOf(detail));
	}

	@Test
	void marksNoAssessmentWhenTheEmailBelongsToNoUser() {
		givenAPlaceWithAssessmentsOf(user(7L), user(8L));
		when(userRepository.findByEmail("ghost@example.com")).thenReturn(Optional.empty());

		PlaceDetailResponse detail = service.getDetail(PLACE_ID, "ghost@example.com");

		assertEquals(List.of(false, false), mineOf(detail));
	}

	@Test
	void asksForAtMostFiftyAssessments() {
		givenAPlaceWithAssessmentsOf();

		service.getDetail(PLACE_ID, null);

		ArgumentCaptor<Limit> limit = ArgumentCaptor.forClass(Limit.class);
		verify(assessmentRepository).findByPlaceIdOrderByVisitDateDescIdDesc(anyLong(), limit.capture());
		assertEquals(50, limit.getValue().max());
	}

	@Test
	void buildsTheSummaryOfEachCriterionFromItsOwnCounts() {
		givenAPlaceWithAssessmentsOf();
		when(assessmentRepository.countEntranceByPlaceId(PLACE_ID))
				.thenReturn(List.of(new AnswerCount(Answer.YES, 3), new AnswerCount(Answer.NO, 1)));
		when(assessmentRepository.countRestroomByPlaceId(PLACE_ID))
				.thenReturn(List.of(new AnswerCount(Answer.UNKNOWN, 2)));
		when(assessmentRepository.countCirculationByPlaceId(PLACE_ID))
				.thenReturn(List.of(new AnswerCount(Answer.NO, 2)));

		PlaceSummaryResponse summary = service.getDetail(PLACE_ID, null).summary();

		assertEquals(new CriterionSummaryResponse(4, 75.0), summary.entrance());
		assertEquals(new CriterionSummaryResponse(0, null), summary.restroom());
		assertEquals(new CriterionSummaryResponse(2, 0.0), summary.circulation());
	}

	private void givenAPlaceWithAssessmentsOf(AppUser... authors) {
		Place place = new Place("Padaria Central", PlaceCategory.OTHER, new BigDecimal("43.41"),
				new BigDecimal("-3.44"), mock(AppUser.class));
		when(placeRepository.findById(PLACE_ID)).thenReturn(Optional.of(place));

		List<Assessment> assessments = java.util.Arrays.stream(authors)
				.map(author -> new Assessment(author, place, Answer.YES, "ok", LocalDate.now(), Answer.YES, Answer.YES))
				.toList();
		when(assessmentRepository.findByPlaceIdOrderByVisitDateDescIdDesc(anyLong(), any(Limit.class)))
				.thenReturn(assessments);
	}

	private static AppUser user(Long id) {
		AppUser user = mock(AppUser.class);
		lenient().when(user.getId()).thenReturn(id);
		return user;
	}

	private static List<Boolean> mineOf(PlaceDetailResponse detail) {
		return detail.assessments().stream().map(PlaceAssessmentResponse::mine).toList();
	}
}
