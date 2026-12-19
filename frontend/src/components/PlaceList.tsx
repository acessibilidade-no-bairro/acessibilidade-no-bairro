import type { Place } from '../api/places'
import { categoryLabel } from '../categories'

export function PlaceList({ places }: { places: Place[] }) {
  return (
    <ul className="place-list">
      {places.map((place) => (
        <li key={place.id}>
          <b>{place.name}</b>: {categoryLabel(place.category)}
        </li>
      ))}
    </ul>
  )
}
