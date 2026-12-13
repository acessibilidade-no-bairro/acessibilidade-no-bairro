// RN01: each criterion accepts only these four answers
export const answers = {
  sim: 'Sim',
  parcial: 'Parcial',
  nao: 'Não',
  'nao-sei': 'Não sei',
} as const

export type Answer = keyof typeof answers

export const criteria = [
  { id: 'entrada-rampa', name: 'Entrada e rampa', shortName: 'Entrada', question: 'Dá para chegar até dentro sem degrau?' },
  { id: 'banheiro', name: 'Banheiro', shortName: 'Banheiro', question: 'Dá para usar o banheiro do lugar?' },
  { id: 'circulacao', name: 'Circulação interna', shortName: 'Circulação', question: 'Dá para se mover entre mesas, corredores e balcão?' },
] as const

export type Criterion = (typeof criteria)[number]['id']

export const icon = {
  criterion: (c: Criterion) => `/identidade/criterios/${c}.svg`,
  state: (a: Answer) => `/identidade/estados/${a}.svg`,
  marker: (a: Answer) => `/identidade/marcadores/${a}.svg`,
}
