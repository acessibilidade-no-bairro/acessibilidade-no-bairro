package br.com.acessibilidadenobairro.assessment;


import java.time.LocalDate;

public record PlaceAssessmentResponse(Long id, Answer entrance, Answer restroom, Answer circulation, String comment, LocalDate visitDate, boolean mine) {

    static public PlaceAssessmentResponse from(Assessment assessment, boolean mine){
        return new PlaceAssessmentResponse(assessment.getId(), assessment.getEntrance(), assessment.getRestroom(), assessment.getCirculation(), assessment.getComment(), assessment.getVisitDate(), mine);
    }

}
