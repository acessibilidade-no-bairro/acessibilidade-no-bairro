import { answers, criteria, icon, type Answer, type Criterion } from '../assessment'

const counts: Record<Criterion, Partial<Record<Answer, number>>> = {
  'entrada-rampa': { sim: 5, parcial: 1 },
  banheiro: { sim: 2, parcial: 3, 'nao-sei': 1 },
  circulacao: { sim: 6 },
}

export function SampleSummary() {
  return (
    <div className="card">
      <small>Exemplo</small>
      <h3>Padaria da Esquina</h3>
      <small>Padaria, 6 avaliações</small>
      <ul>
        {criteria.map((c) => {
          const totals = Object.entries(counts[c.id]) as [Answer, number][]
          return (
            <li key={c.id}>
              <span className="criterion-name">
                <img src={icon.criterion(c.id)} alt="" />
                {c.name}
              </span>
              <div className="dots" aria-hidden="true">
                {totals.flatMap(([a, n]) =>
                  Array.from({ length: n }, (_, i) => <img key={a + i} src={icon.state(a)} alt="" />),
                )}
              </div>
              <small>{totals.map(([a, n]) => `${n} ${answers[a].toLowerCase()}`).join(', ')}</small>
            </li>
          )
        })}
      </ul>
      <small>Última visita avaliada: 3 de dezembro de 2026</small>
    </div>
  )
}
