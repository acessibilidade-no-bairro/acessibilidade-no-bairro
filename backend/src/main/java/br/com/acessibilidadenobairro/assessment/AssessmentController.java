package br.com.acessibilidadenobairro.assessment;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/places/{placeId}/assessments")
@RequiredArgsConstructor
public class AssessmentController {

    private final AssessmentService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AssessmentResponse create(@PathVariable Long placeId, @Valid @RequestBody CreateAssessmentRequest request, Authentication authentication){
        return service.create(placeId,request, authentication.getName());
    }

}
