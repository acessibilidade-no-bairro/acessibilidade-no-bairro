package br.com.acessibilidadenobairro.assessment;

import br.com.acessibilidadenobairro.place.Place;
import br.com.acessibilidadenobairro.place.PlaceRepository;
import br.com.acessibilidadenobairro.shared.exception.ConflictException;
import br.com.acessibilidadenobairro.user.AppUser;
import br.com.acessibilidadenobairro.user.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssessmentServiceTest {

	@Mock
	private AssessmentRepository assessmentRepository;

	@Mock
	private PlaceRepository placeRepository;

	@Mock
	private AppUserRepository appUserRepository;

	@InjectMocks
	private AssessmentService service;

	@Test
	void answersConflictWhenTheDatabaseRejectsAConcurrentDuplicate() {
		AppUser user = mock(AppUser.class);
		Place place = mock(Place.class);
		when(appUserRepository.findByEmail("maria@example.com")).thenReturn(Optional.of(user));
		when(placeRepository.findById(1L)).thenReturn(Optional.of(place));
		when(assessmentRepository.existsByUserAndPlace(user, place)).thenReturn(false);
		when(assessmentRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("unique"));
		CreateAssessmentRequest request = new CreateAssessmentRequest(
				null, Answer.YES, Answer.YES, Answer.YES, LocalDate.now());

		assertThrows(ConflictException.class, () -> service.create(1L, request, "maria@example.com"));
	}
}
