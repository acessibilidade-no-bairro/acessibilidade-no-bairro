import { vi } from 'vitest'
import type { Place, PlaceDetail } from './api/places'

// Help for the tests only: no page imports this file

export function detailOf(place: Place, changes: Partial<PlaceDetail> = {}): PlaceDetail {
  const none = { answers: 0, percentage: null }
  return { ...place, summary: { entrance: none, restroom: none, circulation: none }, assessments: [], ...changes }
}

// Answers the list, and the detail of each place, as the API does
export function stubPlacesApi(details: PlaceDetail[]) {
  const fetchMock = vi.fn(async (url: string) => {
    if (url === '/api/places') {
      return Response.json(details.map(({ summary: _summary, assessments: _assessments, ...place }) => place))
    }
    const detail = details.find(({ id }) => url === `/api/places/${id}`)
    return detail ? Response.json(detail) : new Response('{}', { status: 404 })
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

export type Geolocation = { latitude: number; longitude: number } | 'denied' | 'unavailable' | 'waiting'

export function stubLocation(answer: Geolocation) {
  const getCurrentPosition = vi.fn((onSuccess: PositionCallback, onError: PositionErrorCallback) => {
    if (answer === 'waiting') return
    if (typeof answer === 'object') {
      onSuccess({ coords: answer } as GeolocationPosition)
    } else {
      onError({ code: answer === 'denied' ? 1 : 2, PERMISSION_DENIED: 1 } as GeolocationPositionError)
    }
  })
  Object.defineProperty(navigator, 'geolocation', { value: { getCurrentPosition }, configurable: true })
  return getCurrentPosition
}
