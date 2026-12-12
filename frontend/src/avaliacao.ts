// RN01: cada critério aceita só estas quatro respostas
export const respostas = {
  sim: 'Sim',
  parcial: 'Parcial',
  nao: 'Não',
  'nao-sei': 'Não sei',
} as const

export type Resposta = keyof typeof respostas

export const criterios = [
  { id: 'entrada-rampa', nome: 'Entrada e rampa', curto: 'Entrada', pergunta: 'Dá para chegar até dentro sem degrau?' },
  { id: 'banheiro', nome: 'Banheiro', curto: 'Banheiro', pergunta: 'Dá para usar o banheiro do lugar?' },
  { id: 'circulacao', nome: 'Circulação interna', curto: 'Circulação', pergunta: 'Dá para se mover entre mesas, corredores e balcão?' },
] as const

export type Criterio = (typeof criterios)[number]['id']

export const icone = {
  criterio: (c: Criterio) => `/identidade/criterios/${c}.svg`,
  estado: (r: Resposta) => `/identidade/estados/${r}.svg`,
  marcador: (r: Resposta) => `/identidade/marcadores/${r}.svg`,
}
