export type Position = [latitude: number, longitude: number]
export type LocationResult = { position: Position } | { failure: 'denied' | 'unavailable' }

// Kept only in memory, so the next page does not wait again. Never stored and never sent to our server.
let known: Position | null = null

export function locateUser(): Promise<LocationResult> {
  if (known) {
    return Promise.resolve({ position: known })
  }
  if (!('geolocation' in navigator)) {
    return Promise.resolve({ failure: 'unavailable' })
  }
  return new Promise((resolve) => {
    navigator.geolocation.getCurrentPosition(
      ({ coords }) => {
        known = [coords.latitude, coords.longitude]
        resolve({ position: known })
      },
      (error) => resolve({ failure: error.code === error.PERMISSION_DENIED ? 'denied' : 'unavailable' }),
      // The neighborhood is enough: no GPS, and an answer from the last minutes is fine
      { enableHighAccuracy: false, timeout: 10_000, maximumAge: 300_000 },
    )
  })
}

const MESSAGES = {
  denied: 'A localização está bloqueada no navegador. Libere para este site ou busque sua cidade.',
  unavailable: 'Não foi possível descobrir sua localização. Busque sua cidade.',
}

export function locationMessage(result: LocationResult): string {
  return 'failure' in result ? MESSAGES[result.failure] : 'Mapa na sua localização aproximada.'
}
