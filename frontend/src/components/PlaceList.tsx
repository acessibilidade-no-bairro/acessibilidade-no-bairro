import type { RefObject } from 'react'
import type { Place, PlaceDetail } from '../api/places'
import { type Criterion, icon } from '../assessment'
import { categoryLabel } from '../categories'
import { criterionResult } from '../placeAccessibility'
import { PlaceAccessibility } from './PlaceAccessibility'

type Props = {
  places: Place[]
  details: Record<number, PlaceDetail | 'error'>
  criterion: Criterion
  selectedId: number | null
  buttonsRef: RefObject<Map<number, HTMLButtonElement>>
  onToggle: (place: Place) => void
}

function answerTo(detail: PlaceDetail | 'error' | undefined, criterion: Criterion) {
  if (detail === undefined) return { answer: 'nao-sei' as const, word: 'Carregando…' }
  if (detail === 'error') return { answer: 'nao-sei' as const, word: 'Não carregou' }
  if (detail.assessments.length === 0) return { answer: 'nao-sei' as const, word: 'Ainda sem avaliação' }
  return criterionResult(detail, criterion)
}

// One line per place with the answer to the chosen criterion. Opening it shows the three criteria.
export function PlaceList({ places, details, criterion, selectedId, buttonsRef, onToggle }: Props) {
  return (
    <ul className="nearby" aria-label="Lugares próximos">
      {places.map((place) => {
        const { answer, word } = answerTo(details[place.id], criterion)
        const open = place.id === selectedId
        return (
          <li key={place.id}>
            <button
              type="button"
              ref={(button) => {
                if (button) buttonsRef.current.set(place.id, button)
                else buttonsRef.current.delete(place.id)
              }}
              aria-expanded={open}
              onClick={() => onToggle(place)}
            >
              <img src={icon.state(answer)} alt="" />
              <span>
                {place.name}: <b>{word}</b>
              </span>
            </button>
            {open && (
              <div className="nearby-detail">
                <small>{categoryLabel(place.category)}</small>
                <PlaceAccessibility detail={details[place.id]} />
              </div>
            )}
          </li>
        )
      })}
    </ul>
  )
}
