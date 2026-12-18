package br.com.acessibilidadenobairro.place;

import br.com.acessibilidadenobairro.assessment.Answer;
import br.com.acessibilidadenobairro.assessment.AnswerCount;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CriterionSummaryResponseTest {

	@Test
	void hasNoPercentageWithoutAnyAnswer() {
		CriterionSummaryResponse summary = CriterionSummaryResponse.from(List.of());

		assertEquals(0, summary.answers());
		assertNull(summary.percentage());
	}

	@Test
	void leavesDontKnowOut() {
		CriterionSummaryResponse summary = CriterionSummaryResponse.from(List.of(new AnswerCount(Answer.UNKNOWN, 4)));

		assertEquals(0, summary.answers());
		assertNull(summary.percentage());
	}

	@Test
	void countsPartialAsHalf() {
		CriterionSummaryResponse summary = CriterionSummaryResponse.from(List.of(
				new AnswerCount(Answer.YES, 3),
				new AnswerCount(Answer.PARTIAL, 1),
				new AnswerCount(Answer.NO, 1),
				new AnswerCount(Answer.UNKNOWN, 1)));

		assertEquals(5, summary.answers());
		assertEquals(70.0, summary.percentage());
	}

	@Test
	void givesZeroPercentWhenEveryoneAnsweredNo() {
		CriterionSummaryResponse summary = CriterionSummaryResponse.from(List.of(new AnswerCount(Answer.NO, 2)));

		assertEquals(2, summary.answers());
		assertEquals(0.0, summary.percentage());
	}

	@Test
	void givesExactlyFiftyPercentWhenOpinionsAreSplit() {
		CriterionSummaryResponse summary = CriterionSummaryResponse.from(List.of(
				new AnswerCount(Answer.YES, 1),
				new AnswerCount(Answer.NO, 1)));

		assertEquals(50.0, summary.percentage());
	}
}
