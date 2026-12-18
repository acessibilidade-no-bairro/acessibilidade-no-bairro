package br.com.acessibilidadenobairro.place;

import br.com.acessibilidadenobairro.assessment.PlaceAssessmentResponse;

import java.math.BigDecimal;
import java.util.List;

public record PlaceDetailResponse(Long id, String name, PlaceCategory category, BigDecimal latitude, BigDecimal longitude, PlaceSummaryResponse summary, List<PlaceAssessmentResponse> assessments) {
}
