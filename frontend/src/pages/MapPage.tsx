import L from 'leaflet'
import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { flushSync } from 'react-dom'
import { Link } from 'react-router'
import type { Area } from '../api/geocoding'
import { getPlace, listAllPlaces, type Place, type PlaceDetail } from '../api/places'
import { type Criterion, criteria, icon } from '../assessment'
import { CitySearch } from '../components/CitySearch'
import { PlaceList } from '../components/PlaceList'
import { type Origin, PlaceMap, type View } from '../components/PlaceMap'
import { CITY_RADIUS, NEARBY_RADIUS } from '../map/defaultView'
import { locateUser, locationMessage } from '../map/userLocation'

type State = { status: 'loading' } | { status: 'error' } | { status: 'ready'; places: Place[] }

const NO_PLACES: Place[] = []
// Few places at a time: easier to read, and the list API has no accessibility, so each one needs its own request
const PAGE_SIZE = 5
const LOCATING = 'Procurando sua localização…'

function isInside({ latitude, longitude }: Place, { south, north, west, east }: Area) {
  return latitude >= south && latitude <= north && longitude >= west && longitude <= east
}

function nearestFirst(places: Place[], from: [number, number], isNear: (place: Place, distance: number) => boolean) {
  const start = L.latLng(from)
  return places
    .map((place) => ({ place, distance: start.distanceTo([place.latitude, place.longitude]) }))
    .filter(({ place, distance }) => isNear(place, distance))
    .sort((a, b) => a.distance - b.distance)
    .map(({ place }) => place)
}

export function MapPage() {
  const [state, setState] = useState<State>({ status: 'loading' })
  const [origin, setOrigin] = useState<Origin | null>(null)
  const [view, setView] = useState<View | null>(null)
  const [criterion, setCriterion] = useState<Criterion>('entrada-rampa')
  const [details, setDetails] = useState<Record<number, PlaceDetail | 'error'>>({})
  const [shown, setShown] = useState(PAGE_SIZE)
  const [selectedId, setSelectedId] = useState<number | null>(null)
  const [mapMessage, setMapMessage] = useState(LOCATING)
  const headingRef = useRef<HTMLHeadingElement>(null)
  const buttonsRef = useRef(new Map<number, HTMLButtonElement>())
  const requestedRef = useRef(new Set<number>())
  // The last thing the person asked for wins over a location that arrives late
  const originRequestRef = useRef(0)

  // Entering 'loading' (first render or retry) is what triggers the fetch
  useEffect(() => {
    if (state.status !== 'loading') return
    let active = true
    listAllPlaces()
      .then((places) => {
        if (active) setState({ status: 'ready', places })
      })
      .catch(() => {
        if (active) setState({ status: 'error' })
      })
    return () => {
      active = false
    }
  }, [state.status])

  const places = state.status === 'ready' ? state.places : NO_PLACES

  const nearOrigin = useMemo(() => {
    if (!origin) return NO_PLACES
    return nearestFirst(
      places,
      origin.position,
      (place, distance) =>
        distance <= NEARBY_RADIUS || (distance <= CITY_RADIUS && origin.area !== undefined && isInside(place, origin.area)),
    )
  }, [places, origin])
  const firstPlaces = useMemo(() => nearOrigin.slice(0, PAGE_SIZE), [nearOrigin])

  // Once the person moves the map, the list follows what they are looking at
  const nearby = useMemo(
    () => (view ? nearestFirst(places, view.center, (place) => isInside(place, view.area)) : nearOrigin),
    [places, view, nearOrigin],
  )
  // The open place stays in the list wherever it is in the order
  const visible = useMemo(
    () => nearby.filter((place, index) => index < shown || place.id === selectedId),
    [nearby, shown, selectedId],
  )

  const loadDetail = useCallback((place: Place) => {
    if (requestedRef.current.has(place.id)) return
    requestedRef.current.add(place.id)
    getPlace(place.id)
      .then((detail) => setDetails((known) => ({ ...known, [place.id]: detail })))
      .catch(() => {
        requestedRef.current.delete(place.id) // opening the place again retries
        setDetails((known) => ({ ...known, [place.id]: 'error' }))
      })
  }, [])

  useEffect(() => visible.forEach(loadDetail), [visible, loadDetail])

  const goTo = useCallback((next: Origin) => {
    setOrigin(next)
    setView(null)
    setShown(PAGE_SIZE)
    setSelectedId(null)
  }, [])

  const goToUser = useCallback(() => {
    const request = ++originRequestRef.current
    void locateUser().then((result) => {
      if (request !== originRequestRef.current) return
      if ('position' in result) {
        goTo({ position: result.position, isUser: true })
      }
      setMapMessage(locationMessage(result))
    })
  }, [goTo])

  useEffect(goToUser, [goToUser])

  const followMap = useCallback((next: View) => {
    originRequestRef.current++ // a location that arrives now must not pull the map back
    setView(next)
    setShown(PAGE_SIZE)
    setMapMessage('A lista mostra os lugares desta área do mapa.')
  }, [])

  function retry() {
    // The button disappears, so move focus before it is lost to the body
    headingRef.current?.focus()
    setState({ status: 'loading' })
  }

  function toggle(place: Place) {
    loadDetail(place)
    setSelectedId(selectedId === place.id ? null : place.id)
  }

  function selectOnMap(place: Place) {
    loadDetail(place)
    // What the marker opens is in the list, so take the person there. The row may not exist before this renders.
    flushSync(() => setSelectedId(place.id))
    buttonsRef.current.get(place.id)?.focus()
  }

  return (
    <section className="map-page">
      <div className="w">
        <title>Mapa · Acessibilidade no Bairro</title>
        <div>
          <h1 ref={headingRef} tabIndex={-1}>Lugares próximos</h1>
          <p className="lead">Veja se dá para entrar e usar os lugares perto de você.</p>
          <CitySearch
            onMessage={setMapMessage}
            onFound={(address) => {
              originRequestRef.current++
              goTo({ position: [address.latitude, address.longitude], isUser: false, area: address.area })
            }}
            onLocate={() => {
              setMapMessage(LOCATING)
              goToUser()
            }}
          />
          {/* Always mounted: screen readers announce changes to a live region, not a new one */}
          <p role="status" aria-label="Posição do mapa" className="hint map-message">{mapMessage}</p>
          <Link className="btn" to="/lugares/novo">Cadastrar lugar</Link>
        </div>
        <div className="demo">
          <div className="chips" role="group" aria-label="Critério mostrado no mapa e na lista">
            {criteria.map((item) => (
              <button key={item.id} type="button" aria-pressed={item.id === criterion} onClick={() => setCriterion(item.id)}>
                <img src={icon.criterion(item.id)} alt="" />
                {item.shortName}
              </button>
            ))}
          </div>
          {origin ? (
            <PlaceMap
              origin={origin}
              firstPlaces={firstPlaces}
              places={nearby}
              details={details}
              criterion={criterion}
              selectedId={selectedId}
              onSelect={selectOnMap}
              onMove={followMap}
            />
          ) : (
            <p className="map no-map">Permita a localização ou busque seu bairro para ver o mapa.</p>
          )}
          <p role="status" aria-label="Lugares" className="places-status">
            {state.status === 'loading' && 'Carregando lugares…'}
            {state.status === 'ready' && origin && nearby.length === 0 && (view ? 'Nenhum lugar cadastrado nesta área do mapa.' : 'Nenhum lugar cadastrado por perto ainda.')}
          </p>
          {state.status === 'error' && (
            <div className="places-error">
              <p role="alert">Não foi possível carregar os lugares. Tente novamente mais tarde.</p>
              <button type="button" className="btn retry" onClick={retry}>
                Tentar novamente
              </button>
            </div>
          )}
          {visible.length > 0 && (
            <PlaceList
              places={visible}
              details={details}
              criterion={criterion}
              selectedId={selectedId}
              buttonsRef={buttonsRef}
              onToggle={toggle}
            />
          )}
          {nearby.length > visible.length && (
            <button type="button" className="btn o small more" onClick={() => setShown(shown + PAGE_SIZE)}>
              Mostrar mais lugares
            </button>
          )}
        </div>
      </div>
    </section>
  )
}
