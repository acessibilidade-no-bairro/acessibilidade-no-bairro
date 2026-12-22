import { expect, test } from 'vitest'
import type { PlaceDetail } from './api/places'
import { criterionResult } from './placeAccessibility'
import { detailOf } from './testing'

const place = { id: 1, name: 'Padaria', category: 'OTHER', latitude: 0, longitude: 0 }

function entrance(answers: number, percentage: number | null, own?: 'YES' | 'NO' | 'PARTIAL' | 'UNKNOWN', mine = true) {
  const none = { answers: 0, percentage: null }
  const assessments: PlaceDetail['assessments'] = own
    ? [{ id: 1, entrance: own, restroom: 'UNKNOWN', circulation: 'UNKNOWN', visitDate: '2026-12-01', comment: null, mine }]
    : []
  const detail = detailOf(place, { summary: { entrance: { answers, percentage }, restroom: none, circulation: none }, assessments })
  return criterionResult(detail, 'entrada-rampa')
}

test.each([
  [5, 70, 'sim', 'Sim', '70% favorável, 5 respostas'],
  [1, 100, 'sim', 'Sim', '100% favorável, 1 resposta'],
  [2, 50, 'parcial', 'Opiniões divididas', '2 respostas'],
  [1, 50, 'parcial', 'Parcial', '1 resposta'],
  [4, 25, 'nao', 'Não', '25% favorável, 4 respostas'],
  [3, 0, 'nao', 'Não', '0% favorável, 3 respostas'],
  [300, 50.2, 'sim', 'Sim', '51% favorável, 300 respostas'],
  [300, 49.8, 'nao', 'Não', '49% favorável, 300 respostas'],
  [0, null, 'nao-sei', 'Sem informação', ''],
])('%i answers at %s%% read as %s', (answers, percentage, answer, word, note) => {
  expect(entrance(answers, percentage)).toEqual({ answer, word, note })
})

test('the own answer comes before the estimate', () => {
  expect(entrance(5, 70, 'NO')).toEqual({ answer: 'nao', word: 'Não', note: 'sua avaliação' })
})

test('who answered "não sei" sees the estimate', () => {
  expect(entrance(5, 70, 'UNKNOWN').answer).toBe('sim')
})

test('the answer of another person is not shown as the own one', () => {
  expect(entrance(5, 70, 'NO', false).answer).toBe('sim')
})
