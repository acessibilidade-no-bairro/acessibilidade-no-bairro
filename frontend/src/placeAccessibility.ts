import type { PlaceDetail } from './api/places'
import { type Answer, type Criterion, answerFromApi, answers, criteria } from './assessment'

export type CriterionResult = { answer: Answer; word: string; note: string }

// "Summary Rule" in PRODUCT.md: the person's own answer comes first, then the estimate of everybody.
export function criterionResult(place: PlaceDetail, id: Criterion): CriterionResult {
  const { field } = criteria.find((criterion) => criterion.id === id)!
  const own = place.assessments.find((assessment) => assessment.mine)?.[field]
  if (own && own !== 'UNKNOWN') {
    return { answer: answerFromApi[own], word: answers[answerFromApi[own]], note: 'sua avaliação' }
  }

  const { answers: total, percentage } = place.summary[field]
  if (percentage === null) {
    return { answer: 'nao-sei', word: 'Sem informação', note: '' }
  }
  const count = total === 1 ? '1 resposta' : `${total} respostas`
  if (percentage === 50) {
    return { answer: 'parcial', word: total === 1 ? 'Parcial' : 'Opiniões divididas', note: count }
  }
  // Rounding must not turn 50.4 into a "50%" that reads as divided
  return percentage > 50
    ? { answer: 'sim', word: 'Sim', note: `${Math.max(51, Math.round(percentage))}% favorável, ${count}` }
    : { answer: 'nao', word: 'Não', note: `${Math.min(49, Math.round(percentage))}% favorável, ${count}` }
}
