import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, test, vi } from 'vitest'
import { MapPage } from './MapPage'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

const message = 'Não foi possível carregar os lugares. Tente novamente mais tarde.'

test('shows an error when the network request fails', async () => {
  vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))

  render(<MapPage />)

  expect((await screen.findByRole('alert')).textContent).toBe(message)
})

test('shows an error when the API answers with an error status', async () => {
  const notFound = new Response(JSON.stringify({ title: 'Not Found' }), { status: 404 })
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(notFound))

  render(<MapPage />)

  expect((await screen.findByRole('alert')).textContent).toBe(message)
})

test('shows a status while the places are loading', () => {
  vi.stubGlobal('fetch', vi.fn().mockReturnValue(new Promise(() => {})))

  render(<MapPage />)

  expect(screen.getByRole('status').textContent).toBe('Carregando lugares…')
})

test('says there are no places yet when the list is empty', async () => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('[]')))

  render(<MapPage />)

  expect(await screen.findByText('Nenhum lugar cadastrado ainda.')).toBeTruthy()
  expect(screen.queryByRole('listitem')).toBeNull()
  expect(screen.queryByRole('alert')).toBeNull()
})

test('fetches again when the person asks to retry after an error', async () => {
  const fetchMock = vi
    .fn()
    .mockRejectedValueOnce(new TypeError('Failed to fetch'))
    .mockResolvedValueOnce(new Response('[]'))
  vi.stubGlobal('fetch', fetchMock)

  render(<MapPage />)
  await userEvent.click(await screen.findByRole('button', { name: 'Tentar novamente' }))

  expect(await screen.findByText('Nenhum lugar cadastrado ainda.')).toBeTruthy()
  expect(screen.queryByRole('alert')).toBeNull()
  expect(fetchMock).toHaveBeenCalledTimes(2)
})

const places = [
  { id: 1, name: 'Padaria da Esquina', category: 'FOOD_AND_DRINK', latitude: -23.55, longitude: -46.63 },
  { id: 2, name: 'Posto de Saúde', category: 'HEALTH', latitude: -23.56, longitude: -46.64 },
]

function stubPlaces() {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify(places))))
}

test('lists each place with its name and category', async () => {
  stubPlaces()

  render(<MapPage />)

  const items = await screen.findAllByRole('listitem')
  expect(items.map((item) => item.textContent)).toEqual([
    'Padaria da Esquina: Comida e bebida',
    'Posto de Saúde: Saúde',
  ])
  expect(fetch).toHaveBeenCalledTimes(1)
})

test('shows the map with the OpenStreetMap attribution in every state', async () => {
  vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))

  render(<MapPage />)
  const link = () => screen.getByRole('link', { name: 'OpenStreetMap' })

  expect(link().getAttribute('href')).toBe('https://www.openstreetmap.org/copyright') // loading
  await screen.findByRole('alert')
  expect(link()).toBeTruthy()
})

test.each([
  ['empty', [], 'Nenhum lugar cadastrado ainda.'],
  ['ready', [{ id: 1, name: 'Padaria', category: 'OTHER', latitude: -23.55, longitude: -46.63 }], 'Padaria'],
])('shows the OpenStreetMap attribution in the %s state', async (_state, answer, text) => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify(answer))))

  render(<MapPage />)
  await screen.findByText(text)

  expect(screen.getByRole('link', { name: 'OpenStreetMap' })).toBeTruthy()
})

test('puts one marker per place on the map', async () => {
  stubPlaces()

  render(<MapPage />)
  await screen.findAllByRole('listitem')

  expect(document.querySelectorAll('img.leaflet-marker-icon')).toHaveLength(2)
  for (const { name } of places) {
    expect(screen.getByAltText(name).getAttribute('title')).toBe(name)
  }
})

test('names the focusable map so screen readers can tell what it is', () => {
  vi.stubGlobal('fetch', vi.fn().mockReturnValue(new Promise(() => {})))

  render(<MapPage />)

  const map = screen.getByRole('region', { name: 'Mapa dos lugares' })
  expect(map.classList.contains('leaflet-container')).toBe(true)
  expect(map.getAttribute('tabindex')).toBe('0')
})

test('keeps keyboard focus on the page when the retry button goes away', async () => {
  vi.stubGlobal('fetch', vi.fn().mockRejectedValueOnce(new TypeError('Failed to fetch')).mockReturnValue(new Promise(() => {})))

  render(<MapPage />)
  await userEvent.click(await screen.findByRole('button', { name: 'Tentar novamente' }))

  expect(document.activeElement).toBe(screen.getByRole('heading', { level: 1 }))
})

test('announces loading and the empty list through the same status element', async () => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('[]')))

  render(<MapPage />)
  const status = screen.getByRole('status')
  expect(status.textContent).toBe('Carregando lugares…')

  await screen.findByText('Nenhum lugar cadastrado ainda.')
  expect(screen.getByRole('status')).toBe(status)
  expect(status.textContent).toBe('Nenhum lugar cadastrado ainda.')
})

test('leaves the status empty when there are places', async () => {
  stubPlaces()

  render(<MapPage />)
  await screen.findAllByRole('listitem')

  expect(screen.getByRole('status').textContent).toBe('')
})

test('leaves the status empty when loading fails', async () => {
  vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))

  render(<MapPage />)
  await screen.findByRole('alert')

  expect(screen.getByRole('status').textContent).toBe('')
})
