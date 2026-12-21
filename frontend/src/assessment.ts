export const answers = {
  sim: 'Sim',
  parcial: 'Parcial',
  nao: 'Não',
  'nao-sei': 'Não sei',
} as const

export type Answer = keyof typeof answers

// The same answers with the names the API uses
export const answerToApi = { sim: 'YES', parcial: 'PARTIAL', nao: 'NO', 'nao-sei': 'UNKNOWN' } as const
export type ApiAnswer = (typeof answerToApi)[Answer]
export const answerFromApi: Record<ApiAnswer, Answer> = { YES: 'sim', PARTIAL: 'parcial', NO: 'nao', UNKNOWN: 'nao-sei' }

// field = name of the criterion in the API
export const criteria = [
  { id: 'entrada-rampa', field: 'entrance', name: 'Entrada e rampa', shortName: 'Entrada', question: 'Dá para chegar até dentro sem degrau?' },
  { id: 'banheiro', field: 'restroom', name: 'Banheiro', shortName: 'Banheiro', question: 'Dá para usar o banheiro do lugar?' },
  { id: 'circulacao', field: 'circulation', name: 'Circulação interna', shortName: 'Circulação', question: 'Dá para se mover entre mesas, corredores e balcão?' },
] as const

export type Criterion = (typeof criteria)[number]['id']

export const icon = {
  criterion: (c: Criterion) => `/identidade/criterios/${c}.svg`,
  state: (a: Answer) => `/identidade/estados/${a}.svg`,
  marker: (a: Answer | 'lugar' | 'lugar-selecionado' | 'lugar-sem-avaliacao') => `/identidade/marcadores/${a}.svg`,
}
