import { Link } from 'react-router'
import { answers, criteria, icon, type Answer } from '../assessment'
import { FilterDemo } from '../components/FilterDemo'
import { SampleSummary } from '../components/SampleSummary'

const explanations: Record<Answer, string> = {
  sim: 'Dá para usar',
  parcial: 'Dá, com ressalvas',
  nao: 'Não dá para usar',
  'nao-sei': 'Ainda sem resposta',
}

export function Home() {
  return (
    <>
      <title>Acessibilidade no Bairro</title>

      <div className="hero">
        <div className="w">
          <div>
            <h1>Dá para entrar e usar? Veja antes de sair de casa.</h1>
            <p>Um mapa feito por vizinhos, com avaliações de entrada, banheiro e circulação dos lugares do seu bairro.</p>
            <div className="acts">
              <Link className="btn" to="/mapa">Ver o mapa</Link>
              <a className="btn o" href="#como">Como funciona</a>
            </div>
          </div>
          <FilterDemo />
        </div>
      </div>

      <section id="criterios">
        <div className="w">
          <h2>Três respostas em vez de uma nota</h2>
          <p className="lead">Um lugar pode ter rampa na porta e um banheiro onde a cadeira não entra. Cada critério é avaliado separado.</p>
          <ul className="g3">
            {criteria.map((c) => (
              <li key={c.id}>
                <img src={icon.criterion(c.id)} alt="" />
                <h3>{c.name}</h3>
                <p>{c.question}</p>
              </li>
            ))}
          </ul>
        </div>
      </section>

      <section className="white">
        <div className="w">
          <h2>Fácil de ler, mesmo sem ver as cores</h2>
          <p className="lead">Cada resposta tem forma, texto e cor próprios.</p>
          <ul className="g4">
            {(Object.keys(answers) as Answer[]).map((a) => (
              <li key={a}>
                <img src={icon.state(a)} alt="" />
                <div>
                  <b>{answers[a]}</b>
                  <span>{explanations[a]}</span>
                </div>
              </li>
            ))}
          </ul>
        </div>
      </section>

      <section id="como">
        <div className="w two">
          <div>
            <h2>Como funciona</h2>
            <ol className="steps">
              <li><div><h3>Procure um lugar</h3><p>No mapa ou na lista, sem precisar de conta.</p></div></li>
              <li><div><h3>Veja os detalhes</h3><p>O resumo de cada critério e a data da última visita.</p></div></li>
              <li><div><h3>Conte o que você viu</h3><p>Crie uma conta, cadastre o lugar e avalie. Sua avaliação pode ser editada ou apagada.</p></div></li>
            </ol>
            <p className="lead">Não perguntamos nem guardamos qual é a sua deficiência.</p>
          </div>
          <SampleSummary />
        </div>
      </section>

      <div className="dark">
        <section>
          <div className="w">
            <div>
              <h2>Conhece um lugar do bairro?</h2>
              <p>Sua visita pode evitar que alguém saia de casa e não consiga entrar.</p>
            </div>
            {/* RN03: submitting an assessment requires an account */}
            <Link className="btn y" to="/entrar">Avaliar um lugar</Link>
          </div>
        </section>
      </div>
    </>
  )
}
