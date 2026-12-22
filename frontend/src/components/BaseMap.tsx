import type L from 'leaflet'
import 'leaflet/dist/leaflet.css'
import type { ReactNode, RefObject } from 'react'
import { AttributionControl, MapContainer, TileLayer, ZoomControl } from 'react-leaflet'
import { DEFAULT_CENTER, DEFAULT_ZOOM } from '../map/defaultView'

type Props = {
  label: string
  mapRef: RefObject<L.Map | null>
  center?: [number, number]
  zoom?: number
  children?: ReactNode
}

// What every map of the site shares: OpenStreetMap tiles, attribution, and controls in Portuguese.
// center and zoom only set where the map opens.
export function BaseMap({ label, mapRef, center = DEFAULT_CENTER, zoom = DEFAULT_ZOOM, children }: Props) {
  // The focusable element is Leaflet's own container, which MapContainer does not pass aria props to
  function setUpMap(map: L.Map | null) {
    mapRef.current = map
    map?.getContainer().setAttribute('role', 'region')
    map?.getContainer().setAttribute('aria-label', label)
  }

  return (
    <MapContainer
      ref={setUpMap}
      className="places-map"
      center={center}
      zoom={zoom}
      zoomControl={false}
      attributionControl={false}
    >
      <TileLayer
        url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
        attribution='&copy; colaboradores do <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
      />
      <AttributionControl prefix='<a href="https://leafletjs.com">Leaflet</a>' />
      <ZoomControl zoomInTitle="Aproximar" zoomOutTitle="Afastar" />
      {children}
    </MapContainer>
  )
}
