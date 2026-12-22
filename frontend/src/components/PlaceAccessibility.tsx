import type { PlaceDetail } from '../api/places'
import { criteria, icon } from '../assessment'
import { criterionResult } from '../placeAccessibility'

// Undefined = still loading. The map popup and the list show the same information through this.
export function PlaceAccessibility({ detail }: { detail: PlaceDetail | 'error' | undefined }) {
  if (detail === undefined) {
    return <p className="hint">Carregando acessibilidade…</p>
  }
  if (detail === 'error') {
    return <p className="hint">Não foi possível carregar a acessibilidade.</p>
  }
  if (detail.assessments.length === 0) {
    return <p className="hint">Ainda sem avaliação.</p>
  }

  // The API sends the most recent visit first
  const [year, month, day] = detail.assessments[0].visitDate.split('-')

  return (
    <>
      <ul className="criteria-results">
        {criteria.map(({ id, shortName }) => {
          const { answer, word, note } = criterionResult(detail, id)
          return (
            <li key={id}>
              <img src={icon.criterion(id)} alt="" />
              <span>{shortName}: </span>
              <img src={icon.state(answer)} alt="" />
              <span>
                <b>{word}</b>
                {note && <small> ({note})</small>}
              </span>
            </li>
          )
        })}
      </ul>
      <small>Última visita: {`${day}/${month}/${year}`}</small>
    </>
  )
}
