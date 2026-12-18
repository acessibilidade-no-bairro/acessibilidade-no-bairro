package br.com.acessibilidadenobairro.place;

import br.com.acessibilidadenobairro.assessment.Assessment;
import br.com.acessibilidadenobairro.assessment.AssessmentRepository;
import br.com.acessibilidadenobairro.assessment.PlaceAssessmentResponse;
import br.com.acessibilidadenobairro.shared.exception.ResourceNotFoundException;
import br.com.acessibilidadenobairro.user.AppUser;
import br.com.acessibilidadenobairro.user.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PlaceService {

    static final int MAX_ASSESSMENTS_IN_DETAIL = 50;

    private final PlaceRepository repository;
    private final AppUserRepository userRepository;
    private final AssessmentRepository assessmentRepository;


    @Transactional
    public PlaceResponse create(CreatePlaceRequest request, String email) {
        AppUser author = userRepository.findByEmail(email).orElseThrow();

        Place place = new Place(request.name(), request.category(), request.latitude(), request.longitude(), author);

        Place saved = repository.save(place);

        return PlaceResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<PlaceResponse> listAllPlaces(){

        List<PlaceResponse> frommed = repository.findTop500ByOrderById().stream().map(PlaceResponse::from).toList();

        return frommed;
    }

    @Transactional(readOnly = true)
    public PlaceDetailResponse getDetail(Long id, String email) {
        Place place = repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Place not found"));

        CriterionSummaryResponse entranceById = CriterionSummaryResponse.from(assessmentRepository.countEntranceByPlaceId(id));

        CriterionSummaryResponse placebyId = CriterionSummaryResponse.from(assessmentRepository.countRestroomByPlaceId(id));

        CriterionSummaryResponse circulationById = CriterionSummaryResponse.from(assessmentRepository.countCirculationByPlaceId(id));

        Long singnedInUserId = null;
        if (email != null) {
            Optional<AppUser> box = userRepository.findByEmail(email);
            if (box.isPresent()) {
                singnedInUserId = box.get().getId();
            }
        }

        Long userId = singnedInUserId;

        List<PlaceAssessmentResponse> assessments = assessmentRepository.findByPlaceIdOrderByVisitDateDescIdDesc(id, Limit.of(MAX_ASSESSMENTS_IN_DETAIL)).stream().map(assessment -> {
            boolean mine = userId != null && userId.equals(assessment.getUser().getId());
            return PlaceAssessmentResponse.from(assessment, mine);
        })
        .toList();

        PlaceSummaryResponse summaryResponse = new PlaceSummaryResponse(entranceById, placebyId, circulationById);

        return new PlaceDetailResponse(place.getId(), place.getName(), place.getCategory(), place.getLatitude(), place.getLongitude(), summaryResponse,assessments);

    }

}
