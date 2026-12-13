import { useState } from 'react'
import { answers, criteria, icon, type Answer, type Criterion } from '../assessment'

// Fictional places: they only exist to demonstrate the filter on the home page
const places: { name: string; position: { left: string; top: string }; assessment: Record<Criterion, Answer> }[] = [
  { name: 'Padaria da Esquina', position: { left: '30%', top: '58%' }, assessment: { 'entrada-rampa': 'sim', banheiro: 'parcial', circulacao: 'sim' } },
  { name: 'Livraria do Largo', position: { left: '64%', top: '36%' }, assessment: { 'entrada-rampa': 'parcial', banheiro: 'nao', circulacao: 'sim' } },
  { name: 'Café da Praça', position: { left: '80%', top: '80%' }, assessment: { 'entrada-rampa': 'nao', banheiro: 'nao-sei', circulacao: 'parcial' } },
]

export function FilterDemo() {
  const [filter, setFilter] = useState<Criterion>('entrada-rampa')

  return (
    <div className="demo" role="group" aria-label="Demonstração do filtro por critério">
      <div className="chips">
        {criteria.map((c) => (
          <button key={c.id} type="button" aria-pressed={c.id === filter} onClick={() => setFilter(c.id)}>
            <img src={icon.criterion(c.id)} alt="" />
            {c.shortName}
          </button>
        ))}
      </div>
      <div className="map">
        <svg viewBox="0 0 400 300" preserveAspectRatio="none" aria-hidden="true">
          <path d="M-10 95L410 70M-10 215L410 245M95 -10L130 310M280 -10L250 310" stroke="#fff" strokeWidth="18" fill="none" />
        </svg>
        {places.map((p) => (
          <img key={p.name} className="pin" style={p.position} src={icon.marker(p.assessment[filter])} alt="" />
        ))}
        <span className="tag">Lugares fictícios, só para demonstração</span>
      </div>
      {/* The list is the text version of the map, which is why the markers have an empty alt */}
      <ul className="results" aria-live="polite">
        {places.map((p) => (
          <li key={p.name}>
            <img src={icon.state(p.assessment[filter])} alt="" />
            {p.name}: <b>{answers[p.assessment[filter]]}</b>
          </li>
        ))}
      </ul>
    </div>
  )
}
