import L from 'leaflet'
import markerIcon2x from 'leaflet/dist/images/marker-icon-2x.png'
import markerIcon from 'leaflet/dist/images/marker-icon.png'
import markerShadow from 'leaflet/dist/images/marker-shadow.png'
import 'leaflet/dist/leaflet.css'
import { MapContainer, Marker, Popup, TileLayer, ZoomControl } from 'react-leaflet'
import type { Place } from '../api/places'
import { categoryLabel } from '../categories'
import { DEFAULT_CENTER, DEFAULT_ZOOM } from '../map/defaultView'

// Leaflet's default marker looks for its images next to its CSS, which breaks under Vite: use the
// bundled files, and clear imagePath so Leaflet does not put a folder in front of them
L.Icon.Default.imagePath = ''
L.Icon.Default.mergeOptions({ iconUrl: markerIcon, iconRetinaUrl: markerIcon2x, shadowUrl: markerShadow })

// The focusable element is Leaflet's own container, which MapContainer does not pass aria props to
function nameMapRegion(map: L.Map | null) {
  map?.getContainer().setAttribute('role', 'region')
  map?.getContainer().setAttribute('aria-label', 'Mapa dos lugares')
}

export function PlaceMap({ places }: { places: Place[] }) {
  return (
    <MapContainer ref={nameMapRegion} className="places-map" center={DEFAULT_CENTER} zoom={DEFAULT_ZOOM} zoomControl={false}>
      <TileLayer
        url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
        attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
      />
      <ZoomControl zoomInTitle="Aproximar" zoomOutTitle="Afastar" />
      {places.map((place) => (
        <Marker key={place.id} position={[place.latitude, place.longitude]} title={place.name} alt={place.name}>
          <Popup
            eventHandlers={{
              // Leaflet hardcodes this label in English and has no option for it
              add: (event) =>
                event.target
                  .getElement()
                  ?.querySelector('.leaflet-popup-close-button')
                  ?.setAttribute('aria-label', 'Fechar'),
            }}
          >
            <b>{place.name}</b>
            <br />
            {categoryLabel(place.category)}
          </Popup>
        </Marker>
      ))}
    </MapContainer>
  )
}
