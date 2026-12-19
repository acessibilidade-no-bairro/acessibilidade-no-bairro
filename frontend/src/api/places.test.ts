import { afterEach, expect, test, vi } from 'vitest'
import { listAllPlaces } from './places'

afterEach(() => {
  vi.unstubAllGlobals()
})

test('returns the places the API sends, typed', async () => {
  const bakery = { id: 1, name: 'Padaria', category: 'FOOD_AND_DRINK', latitude: -23.55, longitude: -46.63 }
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify([bakery]))))

  const places = await listAllPlaces()
  // fails the type check (npm run build) if the list loses its type
  const names: string[] = places.map((place) => place.name)

  expect(names).toEqual(['Padaria'])
})
