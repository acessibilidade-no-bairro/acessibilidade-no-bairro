import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { type AssessmentDraft, toApi, today, validateAssessment } from './assessmentForm'

const valid: AssessmentDraft = {
  answers: { 'entrada-rampa': 'sim', banheiro: 'parcial', circulacao: 'nao-sei' },
  visitDate: '2026-12-22',
  comment: '',
}

beforeEach(() => {
  vi.useFakeTimers()
  vi.setSystemTime(new Date(2026, 11, 22, 0, 30))
})
afterEach(() => {
  vi.useRealTimers()
})

const fields = (draft: Partial<AssessmentDraft>) => validateAssessment({ ...valid, ...draft }).map(({ field }) => field)

test('today is the day of the person, even right after midnight', () => {
  expect(today()).toBe('2026-12-22')
  expect(today(new Date(2026, 0, 5, 23, 59))).toBe('2026-01-05')
})

test('asks for every criterion that has no answer', () => {
  expect(fields({ answers: { banheiro: 'nao' } })).toEqual(['entrada-rampa', 'circulacao'])
})

test.each([
  ['2026-12-22', []],
  ['2026-12-23', ['visit-date']],
  ['2000-01-01', []],
  ['1999-12-31', ['visit-date']],
  ['', ['visit-date']],
])('visit date %s', (visitDate, expected) => {
  expect(fields({ visitDate })).toEqual(expected)
})

test('accepts a comment of 500 characters and refuses one of 501', () => {
  expect(fields({ comment: 'a'.repeat(500) })).toEqual([])
  expect(fields({ comment: 'a'.repeat(501) })).toEqual(['comment'])
})

test('sends the names the API uses, and no comment when it is blank', () => {
  expect(toApi({ ...valid, comment: '  ' })).toEqual({
    entrance: 'YES',
    restroom: 'PARTIAL',
    circulation: 'UNKNOWN',
    visitDate: '2026-12-22',
    comment: null,
  })
  expect(toApi({ ...valid, comment: ' Rampa ' }).comment).toBe('Rampa')
})
