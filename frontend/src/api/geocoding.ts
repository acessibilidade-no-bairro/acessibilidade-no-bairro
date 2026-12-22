export type Area = { south: number; north: number; west: number; east: number }
// The area covers the whole result: a building, a neighborhood or a city
export type Address = { id: number; label: string; latitude: number; longitude: number; area?: Area }

// Public Nominatim server. Its policy allows at most 1 request per second, no search on every key
// press, and asks for visible attribution: https://operations.osmfoundation.org/policies/nominatim/
const SERVICE_URL = 'https://nominatim.openstreetmap.org'
const MIN_INTERVAL_MS = 1000
const MAX_RESULTS = 5

const cache = new Map<string, Address[]>()
let nextRequestAt = 0

export type Near = { latitude: number; longitude: number }

// Results in this area come first, but places elsewhere are still found. Rounded to about 10 km, because
// the area may be where the person is.
function areaAround({ latitude, longitude }: Near): string {
  return [longitude - 0.5, latitude + 0.5, longitude + 0.5, latitude - 0.5].map((value) => value.toFixed(1)).join(',')
}

// Waits for a free second. A caller that gave up while waiting does not use the slot.
async function waitTurn(signal?: AbortSignal) {
  while (Date.now() < nextRequestAt) {
    await new Promise((resolve) => setTimeout(resolve, nextRequestAt - Date.now()))
  }
  signal?.throwIfAborted()
  nextRequestAt = Date.now() + MIN_INTERVAL_MS
}

async function ask<T>(path: string, params: Record<string, string>, signal?: AbortSignal): Promise<T> {
  await waitTurn(signal)
  const query = new URLSearchParams({ ...params, format: 'jsonv2', 'accept-language': 'pt-BR' })
  const response = await fetch(`${SERVICE_URL}${path}?${query}`, { signal })
  if (!response.ok) {
    throw new Error(`Address service answered ${response.status}`)
  }
  return response.json()
}

// Nominatim sends the coordinates as text
type SearchResult = { place_id: number; display_name: string; lat: string; lon: string; boundingbox?: string[] }

function toArea(box?: string[]): Area | undefined {
  if (!box) return undefined
  const [south, north, west, east] = box.map(Number)
  return { south, north, west, east }
}

export async function searchAddress(text: string, near?: Near): Promise<Address[]> {
  const query = text.trim()
  const area = near ? areaAround(near) : ''
  const key = `${area} ${query.toLowerCase()}`
  const known = cache.get(key)
  if (known) {
    return known
  }

  const found = await ask<SearchResult[]>('/search', {
    q: query,
    limit: String(MAX_RESULTS),
    ...(area && { viewbox: area }),
  })
  const addresses = found.map((item) => ({
    id: item.place_id,
    label: item.display_name,
    latitude: Number(item.lat),
    longitude: Number(item.lon),
    area: toArea(item.boundingbox),
  }))
  cache.set(key, addresses)
  return addresses
}

// The opposite of searchAddress: the address closest to a point, or null where there is none (at sea, for example)
export async function findAddressAt(latitude: number, longitude: number, signal: AbortSignal): Promise<string | null> {
  const found = await ask<{ display_name?: string }>(
    '/reverse',
    { lat: String(latitude), lon: String(longitude) },
    signal,
  )
  return found.display_name ?? null
}
