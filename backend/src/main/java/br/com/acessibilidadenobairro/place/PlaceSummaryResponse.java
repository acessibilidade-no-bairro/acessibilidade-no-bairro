package br.com.acessibilidadenobairro.place;

public record PlaceSummaryResponse(CriterionSummaryResponse entrance, CriterionSummaryResponse restroom, CriterionSummaryResponse circulation) {
}
