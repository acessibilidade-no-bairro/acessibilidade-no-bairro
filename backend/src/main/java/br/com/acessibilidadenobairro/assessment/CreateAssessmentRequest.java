package br.com.acessibilidadenobairro.assessment;

import br.com.acessibilidadenobairro.shared.validation.NoNullCharacter;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateAssessmentRequest(
        @Size(max = 500) @NoNullCharacter String comment,
        @NotNull Answer entrance,
        @NotNull Answer restroom,
        @NotNull Answer circulation,
        @NotNull @VisitDateInRange LocalDate visitDate
) {
}
