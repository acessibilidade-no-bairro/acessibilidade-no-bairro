package br.com.acessibilidadenobairro.place;

import br.com.acessibilidadenobairro.assessment.AssessmentRepository;
import br.com.acessibilidadenobairro.assessment.PlaceAssessmentResponse;
import br.com.acessibilidadenobairro.shared.exception.ResourceNotFoundException;
import br.com.acessibilidadenobairro.user.AppUser;
import br.com.acessibilidadenobairro.user.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PlaceService {

    static final int MAX_ASSESSMENTS_IN_DETAIL = 50;
    static final int MAX_PLACES_IN_LIST = 500;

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
    public List<PlaceResponse> listAllPlaces(String email, Filter filter){

        boolean entrance = filter.criterion().contains(Criterion.ENTRANCE);
        boolean restroom = filter.criterion().contains(Criterion.RESTROOM);
        boolean circulation = filter.criterion().contains(Criterion.CIRCULATION);

        Long userId = findUserId(email);

        List<PlaceResponse> places = repository.findByFilter(filter.category(), entrance, restroom,circulation, userId, Limit.of(MAX_PLACES_IN_LIST)).stream().map(PlaceResponse::from).toList();

        return places;
    }

    @Transactional(readOnly = true)
    public PlaceDetailResponse getDetail(Long id, String email) {
        Place place = repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Place not found"));

        CriterionSummaryResponse entranceSummary = CriterionSummaryResponse.from(assessmentRepository.countEntranceByPlaceId(id));

        CriterionSummaryResponse restroomSummary = CriterionSummaryResponse.from(assessmentRepository.countRestroomByPlaceId(id));

        CriterionSummaryResponse circulationSummary = CriterionSummaryResponse.from(assessmentRepository.countCirculationByPlaceId(id));

        Long userId = findUserId(email);

        List<PlaceAssessmentResponse> assessments = assessmentRepository.findByPlaceIdOrderByVisitDateDescIdDesc(id, Limit.of(MAX_ASSESSMENTS_IN_DETAIL)).stream().map(assessment -> {
            boolean mine = userId != null && userId.equals(assessment.getUser().getId());
            return PlaceAssessmentResponse.from(assessment, mine);
        })
        .toList();

        PlaceSummaryResponse summaryResponse = new PlaceSummaryResponse(entranceSummary, restroomSummary, circulationSummary);

        return new PlaceDetailResponse(place.getId(), place.getName(), place.getCategory(), place.getLatitude(), place.getLongitude(), summaryResponse,assessments);

    }

    private @Nullable Long findUserId(String email) {
        Long signedInUserId = null;
        if (email != null) {
            Optional<AppUser> user = userRepository.findByEmail(email);
            if (user.isPresent()) {
                signedInUserId = user.get().getId();
            }
        }

        return signedInUserId;
    }

}
