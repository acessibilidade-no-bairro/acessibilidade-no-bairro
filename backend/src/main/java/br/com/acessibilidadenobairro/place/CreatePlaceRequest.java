package br.com.acessibilidadenobairro.place;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CreatePlaceRequest(
        @NotBlank @Size(max = 150)String name,
        @NotNull PlaceCategory category,
        @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
        @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude
){
}
