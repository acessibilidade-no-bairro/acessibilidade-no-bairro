import L from 'leaflet'
import { icon } from '../assessment'

export type MarkerKind = Parameters<typeof icon.marker>[0]

// The files are 48 x 60 and the dot that touches the ground is centered at (24, 53).
// "lugar-selecionado" has a border of 6 around that.
function build(kind: MarkerKind) {
  if (kind === 'lugar-selecionado') {
    return L.icon({ iconUrl: icon.marker(kind), iconSize: [55, 66], iconAnchor: [27.5, 54] })
  }
  return L.icon({ iconUrl: icon.marker(kind), iconSize: [44, 55], iconAnchor: [22, 48.5] })
}

const built = new Map<MarkerKind, L.Icon>()

// The same object every time, so Leaflet only redraws a marker when its kind changes
export function markerIcon(kind: MarkerKind): L.Icon {
  const known = built.get(kind) ?? build(kind)
  built.set(kind, known)
  return known
}
