package br.com.acessibilidadenobairro.assessment;

import br.com.acessibilidadenobairro.place.Place;
import br.com.acessibilidadenobairro.place.PlaceRepository;
import br.com.acessibilidadenobairro.shared.exception.ConflictException;
import br.com.acessibilidadenobairro.shared.exception.ResourceNotFoundException;
import br.com.acessibilidadenobairro.user.AppUser;
import br.com.acessibilidadenobairro.user.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor

public class AssessmentService {
    private final AssessmentRepository assessmentRepository;
    private final PlaceRepository placeRepository;
    private final AppUserRepository appUserRepository;

    static final String ALREADY_ASSESSED = "You have already assessed this place";

    @Transactional
    public AssessmentResponse create(Long placeId, CreateAssessmentRequest request, String email){
        AppUser user = appUserRepository.findByEmail(email).orElseThrow();

        Place place = placeRepository.findById(placeId).orElseThrow(() -> new ResourceNotFoundException("place Not Found"));

        if (assessmentRepository.existsByUserAndPlace(user, place)){
            throw new ConflictException(ALREADY_ASSESSED);
        }

       Assessment assessment = new Assessment(user, place, request.entrance(), request.comment(), request.visitDate(), request.restroom(), request.circulation());

        try {
            Assessment saved =  assessmentRepository.saveAndFlush(assessment);
            return AssessmentResponse.from(saved);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException(ALREADY_ASSESSED);
        }

    }
}
