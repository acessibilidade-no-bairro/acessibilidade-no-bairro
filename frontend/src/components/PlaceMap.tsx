import L from 'leaflet'
import { useEffect, useRef } from 'react'
import { CircleMarker, Marker, Tooltip, useMapEvents } from 'react-leaflet'
import type { Area } from '../api/geocoding'
import type { Place, PlaceDetail } from '../api/places'
import type { Criterion } from '../assessment'
import { type MarkerKind, markerIcon } from '../map/markers'
import { criterionResult } from '../placeAccessibility'
import { BaseMap } from './BaseMap'

export type Origin = { position: [number, number]; isUser: boolean; area?: Area }

// What the person is looking at after moving the map
export type View = { center: [number, number]; area: Area }

type ViewProps = { origin: Origin; firstPlaces: Place[]; onMove: (view: View) => void }

// Opens the map around the origin with the first places in view. From then on the person is free to go
// anywhere, and the page is told what they are looking at.
function MapView({ origin, firstPlaces, onMove }: ViewProps) {
  const openingRef = useRef(false)
  const openedRef = useRef<Origin | null>(null)
  const movedRef = useRef(false)
  const map = useMapEvents({
    movestart: () => {
      if (!openingRef.current) movedRef.current = true
    },
    moveend: () => {
      if (openingRef.current) return
      movedRef.current = true // resizing the map has no movestart
      const { lat, lng } = map.getCenter().wrap()
      const bounds = map.getBounds()
      // Past the edge of the world the longitudes go on (190 instead of -170), so bring them back
      const shift = lng - map.getCenter().lng
      onMove({
        center: [lat, lng],
        area: { south: bounds.getSouth(), north: bounds.getNorth(), west: bounds.getWest() + shift, east: bounds.getEast() + shift },
      })
    },
  })

  useEffect(() => {
    // The places may arrive after the person moved the map. Only a new origin takes it from where they left it.
    if (openedRef.current !== origin) movedRef.current = false
    openedRef.current = origin
    if (movedRef.current) return

    const points = firstPlaces.map((place): [number, number] => [place.latitude, place.longitude])
    // The middle of a searched city may be far from its places, so it only counts when there are none
    if (origin.isUser || points.length === 0) {
      points.push(origin.position)
    }
    openingRef.current = true
    map.fitBounds(L.latLngBounds(points), { padding: [44, 44], maxZoom: 15, animate: false })
    openingRef.current = false
  }, [map, origin, firstPlaces])
  return null
}

function markerKind(detail: PlaceDetail | 'error' | undefined, criterion: Criterion): MarkerKind {
  if (detail === undefined || detail === 'error') {
    return 'lugar'
  }
  return detail.assessments.length === 0 ? 'lugar-sem-avaliacao' : criterionResult(detail, criterion).answer
}

type Props = {
  origin: Origin
  firstPlaces: Place[]
  places: Place[]
  details: Record<number, PlaceDetail | 'error'>
  criterion: Criterion
  selectedId: number | null
  onSelect: (place: Place) => void
  onMove: (view: View) => void
}

export function PlaceMap({ origin, firstPlaces, places, details, criterion, selectedId, onSelect, onMove }: Props) {
  const mapRef = useRef<L.Map | null>(null)

  return (
    <BaseMap label="Mapa dos lugares próximos" mapRef={mapRef} center={origin.position} zoom={15}>
      <MapView origin={origin} firstPlaces={firstPlaces} onMove={onMove} />
      {origin.isUser && (
        <CircleMarker center={origin.position} radius={9} interactive={false} pathOptions={{ color: '#3A1245', weight: 3, fillColor: '#FFC91F', fillOpacity: 1 }} />
      )}
      {places.map((place) => (
        <Marker
          key={place.id}
          position={[place.latitude, place.longitude]}
          icon={markerIcon(markerKind(details[place.id], criterion))}
          title={place.name}
          alt={place.name}
          zIndexOffset={place.id === selectedId ? 1000 : 0}
          eventHandlers={{
            click: () => onSelect(place),
            // Leaflet makes the marker a button, but only answers Enter when it has a popup
            keydown: ({ originalEvent }) => {
              if (originalEvent.key === 'Enter' || originalEvent.key === ' ') {
                originalEvent.preventDefault() // the focus moves to the list, which must not get the same key
                onSelect(place)
              }
            },
          }}
        >
          {place.id === selectedId && (
            <Tooltip permanent direction="bottom">
              {place.name}
            </Tooltip>
          )}
        </Marker>
      ))}
    </BaseMap>
  )
}
