import { afterEach, beforeEach, expect, test, vi } from 'vitest'

const paulista = { place_id: 7, display_name: 'Avenida Paulista, São Paulo', lat: '-23.5615', lon: '-46.6565', boundingbox: ['-23.6', '-23.5', '-46.7', '-46.6'] }

beforeEach(() => {
  vi.resetModules() // the cache and the time of the last request live in the module
  vi.useFakeTimers()
})

afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

async function load(...responses: Response[]) {
  const fetchMock = vi.fn()
  responses.forEach((response) => fetchMock.mockResolvedValueOnce(response))
  vi.stubGlobal('fetch', fetchMock)
  const geocoding = await import('./geocoding')
  return { fetchMock, ...geocoding }
}

test('sends the text to the search service and turns the coordinates into numbers', async () => {
  const { fetchMock, searchAddress } = await load(new Response(JSON.stringify([paulista])))

  expect(await searchAddress('  Avenida Paulista & Augusta ')).toEqual([
    {
      id: 7,
      label: 'Avenida Paulista, São Paulo',
      latitude: -23.5615,
      longitude: -46.6565,
      area: { south: -23.6, north: -23.5, west: -46.7, east: -46.6 },
    },
  ])
  const url = new URL(fetchMock.mock.calls[0][0])
  expect(url.origin + url.pathname).toBe('https://nominatim.openstreetmap.org/search')
  expect(url.searchParams.get('q')).toBe('Avenida Paulista & Augusta')
})

test('waits one second between two requests', async () => {
  const { fetchMock, searchAddress } = await load(new Response('[]'), new Response('[]'))
  await searchAddress('first')

  const second = searchAddress('second')
  await vi.advanceTimersByTimeAsync(999)
  expect(fetchMock).toHaveBeenCalledTimes(1)
  await vi.advanceTimersByTimeAsync(1)
  await second
  expect(fetchMock).toHaveBeenCalledTimes(2)
})

test('does not ask again for the same text', async () => {
  const { fetchMock, searchAddress } = await load(new Response(JSON.stringify([paulista])))
  const first = await searchAddress('Avenida Paulista')

  expect(await searchAddress('avenida paulista ')).toEqual(first)
  expect(fetchMock).toHaveBeenCalledTimes(1)
})

test('fails when the service answers with an error, and does not remember it', async () => {
  const { searchAddress } = await load(new Response('', { status: 429 }), new Response('[]'))

  await expect(searchAddress('Avenida Paulista')).rejects.toThrow('429')

  const retry = searchAddress('Avenida Paulista')
  await vi.advanceTimersByTimeAsync(1000)
  expect(await retry).toEqual([])
})

test('finds the address of a point, or null where there is none', async () => {
  const { fetchMock, findAddressAt } = await load(
    new Response(JSON.stringify(paulista)),
    new Response(JSON.stringify({ error: 'Unable to geocode' })),
  )

  expect(await findAddressAt(-23.5615, -46.6565, new AbortController().signal)).toBe('Avenida Paulista, São Paulo')
  const url = new URL(fetchMock.mock.calls[0][0])
  expect(url.pathname).toBe('/reverse')
  expect([url.searchParams.get('lat'), url.searchParams.get('lon')]).toEqual(['-23.5615', '-46.6565'])

  const atSea = findAddressAt(-30, -30, new AbortController().signal)
  await vi.advanceTimersByTimeAsync(1000)
  expect(await atSea).toBeNull()
})

test('a lookup given up while waiting makes no request and does not delay the next one', async () => {
  const { fetchMock, findAddressAt } = await load(new Response('{}'), new Response('{}'))
  await findAddressAt(1, 1, new AbortController().signal)

  const givenUp = new AbortController()
  const second = findAddressAt(2, 2, givenUp.signal)
  const secondFails = expect(second).rejects.toThrow()
  givenUp.abort()
  const third = findAddressAt(3, 3, new AbortController().signal)
  await vi.advanceTimersByTimeAsync(1000)
  await secondFails
  await third

  expect(fetchMock).toHaveBeenCalledTimes(2)
  expect(new URL(fetchMock.mock.calls[1][0]).searchParams.get('lat')).toBe('3')
})

test('puts nearby results first, telling the service only the approximate area', async () => {
  const { fetchMock, searchAddress } = await load(new Response('[]'), new Response('[]'))
  await searchAddress('Mercado', { latitude: -8.0631234, longitude: -34.8780987 })

  const anywhere = searchAddress('Mercado')
  await vi.advanceTimersByTimeAsync(1000)
  await anywhere

  const area = (call: number) => new URL(fetchMock.mock.calls[call][0]).searchParams.get('viewbox')
  expect(area(0)).toBe('-35.4,-7.6,-34.4,-8.6')
  expect(area(1)).toBeNull()
})
