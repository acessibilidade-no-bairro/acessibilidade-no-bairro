import { criterios, icone, respostas, type Criterio, type Resposta } from '../avaliacao'

const contagem: Record<Criterio, Partial<Record<Resposta, number>>> = {
  'entrada-rampa': { sim: 5, parcial: 1 },
  banheiro: { sim: 2, parcial: 3, 'nao-sei': 1 },
  circulacao: { sim: 6 },
}

export function ResumoExemplo() {
  return (
    <div className="card">
      <small>Exemplo</small>
      <h3>Padaria da Esquina</h3>
      <small>Padaria, 6 avaliações</small>
      <ul>
        {criterios.map((c) => {
          const totais = Object.entries(contagem[c.id]) as [Resposta, number][]
          return (
            <li key={c.id}>
              <span className="cn">
                <img src={icone.criterio(c.id)} alt="" />
                {c.nome}
              </span>
              <div className="dots" aria-hidden="true">
                {totais.flatMap(([r, n]) =>
                  Array.from({ length: n }, (_, i) => <img key={r + i} src={icone.estado(r)} alt="" />),
                )}
              </div>
              <small>{totais.map(([r, n]) => `${n} ${respostas[r].toLowerCase()}`).join(', ')}</small>
            </li>
          )
        })}
      </ul>
      <small>Última visita avaliada: 3 de dezembro de 2026</small>
    </div>
  )
}
