import type { NewAssessment } from './api/places'
import { type Answer, answerToApi, type Criterion, criteria } from './assessment'
import type { FormError } from './components/ErrorSummary'

export const COMMENT_MAX = 500
const OLDEST_VISIT = '2000-01-01'

export type AssessmentDraft = { answers: Partial<Record<Criterion, Answer>>; visitDate: string; comment: string }

// The person's own day, not the server's (toISOString would give the UTC day)
export function today(now = new Date()): string {
  const pad = (value: number) => String(value).padStart(2, '0')
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
}

export function emptyAssessment(): AssessmentDraft {
  return { answers: {}, visitDate: today(), comment: '' }
}

// Same rules as the API (backend/README.md)
export function validateAssessment({ answers, visitDate, comment }: AssessmentDraft): FormError[] {
  const errors: FormError[] = criteria
    .filter(({ id }) => !answers[id])
    .map(({ id, name }) => ({ field: id, message: `Responda sobre ${name.toLowerCase()}. Se não souber, marque “Não sei”.` }))
  if (!visitDate) {
    errors.push({ field: 'visit-date', message: 'Informe a data da visita.' })
  } else if (visitDate > today()) {
    errors.push({ field: 'visit-date', message: 'A data da visita não pode ser depois de hoje.' })
  } else if (visitDate < OLDEST_VISIT) {
    errors.push({ field: 'visit-date', message: 'A data da visita precisa ser de 2000 em diante.' })
  }
  if (comment.trim().length > COMMENT_MAX) {
    errors.push({ field: 'comment', message: `O comentário pode ter até ${COMMENT_MAX} caracteres.` })
  }
  return errors
}

// Call it only after validateAssessment found nothing: every criterion has an answer
export function toApi({ answers, visitDate, comment }: AssessmentDraft): NewAssessment {
  const answer = (id: Criterion) => answerToApi[answers[id] ?? 'nao-sei']
  return {
    entrance: answer('entrada-rampa'),
    restroom: answer('banheiro'),
    circulation: answer('circulacao'),
    visitDate,
    comment: comment.trim() || null,
  }
}
