package br.com.acessibilidadenobairro.place;

import br.com.acessibilidadenobairro.shared.validation.NoNullCharacter;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CreatePlaceRequest(
        @NotBlank @Size(max = 150) @NoNullCharacter String name,
        @NotNull PlaceCategory category,
        @NotNull @DecimalMin("-90") @DecimalMax("90") @Digits(integer = 3, fraction = 20) BigDecimal latitude,
        @NotNull @DecimalMin("-180") @DecimalMax("180") @Digits(integer = 3, fraction = 20) BigDecimal longitude
){
}
