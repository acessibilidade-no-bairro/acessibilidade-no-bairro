import type L from 'leaflet'
import { useEffect, useRef, useState } from 'react'
import { Marker, useMapEvents } from 'react-leaflet'
import { type Address, findAddressAt, searchAddress } from '../api/geocoding'
import { markerIcon } from '../map/markers'
import { NEARBY_ZOOM } from '../map/defaultView'
import { locateUser, locationMessage } from '../map/userLocation'
import { BaseMap } from './BaseMap'
import { StartAtUser } from './StartAtUser'

export type Point = { latitude: number; longitude: number }

const CLOSE_ZOOM = 17
// Farther out than this, the map does not say in which city the person is looking
const CITY_ZOOM = 9

// 6 decimal places is about 10 cm. wrap() brings back a longitude over 180 when the map was dragged around the world.
function toPoint(position: L.LatLng): Point {
  const { lat, lng } = position.wrap()
  return { latitude: Number(lat.toFixed(6)), longitude: Number(lng.toFixed(6)) }
}

function PickedMarker({ point, onPick }: { point: Point | null; onPick: (point: Point) => void }) {
  useMapEvents({ click: (event) => onPick(toPoint(event.latlng)) })

  return (
    point && (
      <Marker
        position={[point.latitude, point.longitude]}
        alt="Ponto do lugar"
        icon={markerIcon('lugar-selecionado')}
        draggable
        keyboard={false}
        eventHandlers={{ dragend: (event) => onPick(toPoint(event.target.getLatLng())) }}
      />
    )
  )
}

type Props = {
  id: string
  address: string
  onAddressChange: (address: string) => void
  point: Point | null
  onPointChange: (point: Point | null) => void
  error?: string
}

// The person never types coordinates. Three ways to set the point: pick a result of the address search,
// click the map (or drag the marker), or move the map with the arrow keys and mark its center.
export function PointPicker({ id, address, onAddressChange, point, onPointChange, error }: Props) {
  const mapRef = useRef<L.Map | null>(null)
  const searchingRef = useRef(false)
  const lookupRef = useRef<AbortController | null>(null)
  const [results, setResults] = useState<Address[]>([])
  const [pickedId, setPickedId] = useState<number | null>(null)
  const [status, setStatus] = useState(point ? 'Ponto marcado no mapa.' : '')
  const [searchError, setSearchError] = useState('')

  const hintId = `${id}-hint`
  const errorId = `${id}-error`

  const settledRef = useRef(point !== null)
  // The point stands for the text of the address, and not for a place marked on the map. A form that comes back
  // after signing in does not say which one it was, so a point with an address counts as coming from it.
  const fromAddressRef = useRef(point !== null && address !== '')

  // Leaving the page must not fill the address of the next form
  useEffect(() => () => lookupRef.current?.abort(), [])

  async function search() {
    if (searchingRef.current) {
      return
    }
    setSearchError('')
    if (!address.trim()) {
      setStatus('')
      setSearchError('Digite um endereço para buscar.')
      return
    }

    lookupRef.current?.abort()
    searchingRef.current = true
    setResults([])
    clearPoint() // if nothing is found, the old point must not be registered with the new address
    setStatus('Buscando endereço…')
    try {
      const map = mapRef.current
      const center = map && map.getZoom() >= CITY_ZOOM ? toPoint(map.getCenter()) : undefined
      const found = await searchAddress(address, center)
      setResults(found)
      if (found.length === 0) {
        setStatus('Nenhum endereço encontrado. Tente com a rua, o número e a cidade, ou marque o ponto no mapa.')
      } else {
        setStatus(
          found.length === 1
            ? '1 endereço encontrado. Selecione para marcar o ponto.'
            : `${found.length} endereços encontrados. Selecione um para marcar o ponto.`,
        )
      }
    } catch {
      setStatus('')
      setSearchError('Não foi possível buscar agora. Tente de novo em instantes ou marque o ponto no mapa.')
    } finally {
      searchingRef.current = false
    }
  }

  function clearPoint() {
    setPickedId(null)
    if (point) {
      onPointChange(null)
    }
  }

  function changeAddress(text: string) {
    lookupRef.current?.abort() // do not write over what the person is typing
    onAddressChange(text)
    if (point && fromAddressRef.current) {
      clearPoint()
      setStatus('O endereço mudou, então o ponto foi desmarcado. Busque de novo ou marque o ponto no mapa.')
    }
  }

  async function goToUser() {
    settledRef.current = true
    lookupRef.current?.abort()
    setStatus('Procurando sua localização…')
    const result = await locateUser()
    if ('position' in result) {
      mapRef.current?.setView(result.position, NEARBY_ZOOM)
    }
    setStatus(locationMessage(result))
  }

  function pickAddress(result: Address) {
    lookupRef.current?.abort()
    settledRef.current = true
    fromAddressRef.current = true
    onPointChange({ latitude: result.latitude, longitude: result.longitude })
    setPickedId(result.id)
    setStatus('Ponto marcado no endereço escolhido.')
    mapRef.current?.setView([result.latitude, result.longitude], CLOSE_ZOOM)
  }

  async function pickOnMap(picked: Point) {
    settledRef.current = true
    fromAddressRef.current = false
    onPointChange(picked)
    setPickedId(null)
    setSearchError('')
    setStatus('Ponto marcado no mapa. Buscando o endereço…')

    // Only the last point matters: a new one gives up on the lookup of the previous one
    lookupRef.current?.abort()
    const lookup = new AbortController()
    lookupRef.current = lookup
    let found: string | null = null
    try {
      found = await findAddressAt(picked.latitude, picked.longitude, lookup.signal)
    } catch {
      // The point is what gets registered, so it is still valid without an address
    }
    if (lookup.signal.aborted) {
      return
    }
    // With no address found, the old text would describe another point
    onAddressChange(found ?? '')
    setStatus(
      found
        ? `Ponto marcado perto de: ${found}`
        : 'Ponto marcado no mapa. Não encontramos o endereço, mas você pode cadastrar assim mesmo.',
    )
  }

  return (
    <fieldset className="point-picker">
      <legend>Onde fica</legend>
      <div className="field">
        <label htmlFor={id}>Endereço</label>
        <p id={hintId} className="hint">
          Rua, número e cidade, ou o nome do lugar. Depois de buscar, escolha um resultado.
        </p>
        {error && <p id={errorId} className="field-error">{error}</p>}
        <div className="search-row">
          <input
            id={id}
            type="text"
            autoComplete="off"
            value={address}
            onChange={(event) => changeAddress(event.target.value)}
            onKeyDown={(event) => {
              // Enter searches here, instead of sending the whole form
              if (event.key === 'Enter') {
                event.preventDefault()
                void search()
              }
            }}
            aria-invalid={error ? true : undefined}
            aria-describedby={error ? `${hintId} ${errorId}` : hintId}
          />
          <button type="button" className="btn o" onClick={() => void search()}>
            Buscar endereço
          </button>
        </div>
      </div>
      {/* Both always mounted: screen readers announce changes to a live region, not a new one */}
      <p role="status">{status}</p>
      <p role="alert" className="field-error">{searchError}</p>
      {results.length > 0 && (
        <>
          <ul className="address-results" aria-label="Endereços encontrados">
            {results.map((result) => (
              <li key={result.id}>
                <button type="button" aria-pressed={result.id === pickedId} onClick={() => pickAddress(result)}>
                  <span aria-hidden="true">{result.id === pickedId ? '✓' : ''}</span>
                  {result.label}
                </button>
              </li>
            ))}
          </ul>
          <small>
            Busca de endereços: © colaboradores do{' '}
            <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>
          </small>
        </>
      )}
      <p className="hint">
        Para ajustar, clique no mapa ou arraste o marcador. No teclado, mova o mapa com as setas e use o botão
        “Marcar o centro do mapa”.
      </p>
      <div className="picker-map">
        <BaseMap
          label="Mapa para marcar o ponto"
          mapRef={mapRef}
          center={point ? [point.latitude, point.longitude] : undefined}
          zoom={point ? CLOSE_ZOOM : undefined}
        >
          <StartAtUser settledRef={settledRef} />
          <PickedMarker point={point} onPick={(picked) => void pickOnMap(picked)} />
        </BaseMap>
        <span className="crosshair" aria-hidden="true" />
      </div>
      <div className="acts">
        <button
          type="button"
          className="btn o"
          onClick={() => mapRef.current && void pickOnMap(toPoint(mapRef.current.getCenter()))}
        >
          Marcar o centro do mapa
        </button>
        <button
          type="button"
          className="btn o"
          onClick={() => void goToUser()}
        >
          Ir para minha localização
        </button>
      </div>
    </fieldset>
  )
}
