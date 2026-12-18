package br.com.acessibilidadenobairro.place;

import br.com.acessibilidadenobairro.assessment.Answer;
import br.com.acessibilidadenobairro.assessment.AnswerCount;

import java.util.List;

public record CriterionSummaryResponse(long answers, Double percentage) {

    static CriterionSummaryResponse from(List<AnswerCount> counts){
        long yes = totalOf(counts, Answer.YES);
        long partial = totalOf(counts, Answer.PARTIAL);
        long no = totalOf(counts, Answer.NO);

        long answers = yes + partial + no;

        if (answers == 0) {
            return new CriterionSummaryResponse(0, null);
        }

        double points = yes + 0.5 * partial;
        return new CriterionSummaryResponse(answers, points / answers * 100.0);
    }

    private static long totalOf(List<AnswerCount> counts, Answer answer){
        for (AnswerCount count : counts) {
            if (count.answer() == answer) {
                return count.total();
            }
        }
        return 0;
    }

}
