package br.com.acessibilidadenobairro.assessment;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateAssessmentRequest(
        @Size(max = 500)String comment,
        @NotNull Answer entrance,
        @NotNull Answer restroom,
        @NotNull Answer circulation,
        @NotNull
        LocalDate visitDate
) {

    @AssertTrue(message = "Visit date must be between 2000-01-01 and tomorrow")
     boolean isVisitDateInRange(){

        if (visitDate == null){
            return true;
        }

        boolean before = visitDate.isBefore(LocalDate.of(2000, 01, 01));

        boolean after = visitDate.isAfter(LocalDate.now().plusDays(1));

        return !before && !after;


    }

}
