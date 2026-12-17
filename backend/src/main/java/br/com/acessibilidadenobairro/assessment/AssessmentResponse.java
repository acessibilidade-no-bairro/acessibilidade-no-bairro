package br.com.acessibilidadenobairro.assessment;

import jakarta.validation.constraints.AssertTrue;

import java.time.LocalDate;

public record AssessmentResponse(Long id, String comment, Answer entrance, Answer restroom, Answer circulation,
                                 LocalDate visitDate )
{

    static AssessmentResponse from(Assessment assessment){
        return new AssessmentResponse(assessment.getId(), assessment.getComment(), assessment.getEntrance(),assessment.getRestroom(),assessment.getCirculation(),assessment.getVisitDate());
    }


}
