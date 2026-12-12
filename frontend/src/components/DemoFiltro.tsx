import { useState } from 'react'
import { criterios, icone, respostas, type Criterio, type Resposta } from '../avaliacao'

// Lugares fictícios: servem só para demonstrar o filtro na página inicial
const lugares: { nome: string; posicao: { left: string; top: string }; avaliacao: Record<Criterio, Resposta> }[] = [
  { nome: 'Padaria da Esquina', posicao: { left: '30%', top: '58%' }, avaliacao: { 'entrada-rampa': 'sim', banheiro: 'parcial', circulacao: 'sim' } },
  { nome: 'Livraria do Largo', posicao: { left: '64%', top: '36%' }, avaliacao: { 'entrada-rampa': 'parcial', banheiro: 'nao', circulacao: 'sim' } },
  { nome: 'Café da Praça', posicao: { left: '80%', top: '80%' }, avaliacao: { 'entrada-rampa': 'nao', banheiro: 'nao-sei', circulacao: 'parcial' } },
]

export function DemoFiltro() {
  const [filtro, setFiltro] = useState<Criterio>('entrada-rampa')

  return (
    <div className="demo" role="group" aria-label="Demonstração do filtro por critério">
      <div className="chips">
        {criterios.map((c) => (
          <button key={c.id} type="button" aria-pressed={c.id === filtro} onClick={() => setFiltro(c.id)}>
            <img src={icone.criterio(c.id)} alt="" />
            {c.curto}
          </button>
        ))}
      </div>
      <div className="map">
        <svg viewBox="0 0 400 300" preserveAspectRatio="none" aria-hidden="true">
          <path d="M-10 95L410 70M-10 215L410 245M95 -10L130 310M280 -10L250 310" stroke="#fff" strokeWidth="18" fill="none" />
        </svg>
        {lugares.map((l) => (
          <img key={l.nome} className="pin" style={l.posicao} src={icone.marcador(l.avaliacao[filtro])} alt="" />
        ))}
        <span className="tag">Lugares fictícios, só para demonstração</span>
      </div>
      {/* A lista é a versão em texto do mapa, por isso os marcadores têm alt vazio */}
      <ul className="res" aria-live="polite">
        {lugares.map((l) => (
          <li key={l.nome}>
            <img src={icone.estado(l.avaliacao[filtro])} alt="" />
            {l.nome}: <b>{respostas[l.avaliacao[filtro]]}</b>
          </li>
        ))}
      </ul>
    </div>
  )
}
