import { act, cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import { searchAddress } from '../api/geocoding'
import { detailOf, stubLocation, stubPlacesApi } from '../testing'

vi.mock('../api/geocoding', () => ({ searchAddress: vi.fn(), findAddressAt: vi.fn() }))
const searchMock = vi.mocked(searchAddress)
const home = { latitude: -8.05, longitude: -34.9 }
let MapPage: typeof import('./MapPage').MapPage

beforeEach(async () => {
  // The location found is remembered in a module: a new copy of it for every test
  vi.resetModules()
  ;({ MapPage } = await import('./MapPage'))
  stubLocation(home)
})

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

// The page has a link, which needs a router around it
function renderPage() {
  render(<MapPage />, { wrapper: MemoryRouter })
}

const message = 'Não foi possível carregar os lugares. Tente novamente mais tarde.'

test('shows an error when the network request fails', async () => {
  vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))

  renderPage()

  expect((await screen.findByRole('alert')).textContent).toBe(message)
})

test('shows an error when the API answers with an error status', async () => {
  const notFound = new Response(JSON.stringify({ title: 'Not Found' }), { status: 404 })
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(notFound))

  renderPage()

  expect((await screen.findByRole('alert')).textContent).toBe(message)
})

test('shows a status while the places are loading', () => {
  vi.stubGlobal('fetch', vi.fn().mockReturnValue(new Promise(() => {})))

  renderPage()

  expect(screen.getByRole('status', { name: 'Lugares' }).textContent).toBe('Carregando lugares…')
})

test('says there are no places yet when the list is empty', async () => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('[]')))

  renderPage()

  expect(await screen.findByText('Nenhum lugar cadastrado por perto ainda.')).toBeTruthy()
  expect(screen.queryByRole('listitem')).toBeNull()
  expect(screen.queryByRole('alert')).toBeNull()
})

test('fetches again when the person asks to retry after an error', async () => {
  const fetchMock = vi
    .fn()
    .mockRejectedValueOnce(new TypeError('Failed to fetch'))
    .mockResolvedValueOnce(new Response('[]'))
  vi.stubGlobal('fetch', fetchMock)

  renderPage()
  await userEvent.click(await screen.findByRole('button', { name: 'Tentar novamente' }))

  expect(await screen.findByText('Nenhum lugar cadastrado por perto ainda.')).toBeTruthy()
  expect(screen.queryByRole('alert')).toBeNull()
  expect(fetchMock).toHaveBeenCalledTimes(2)
})

const bakery = detailOf(
  { id: 1, name: 'Padaria da Esquina', category: 'FOOD_AND_DRINK', latitude: -8.06, longitude: -34.88 },
  {
    summary: {
      entrance: { answers: 5, percentage: 70 },
      restroom: { answers: 2, percentage: 0 },
      circulation: { answers: 0, percentage: null },
    },
    assessments: [
      { id: 9, entrance: 'YES', restroom: 'NO', circulation: 'UNKNOWN', visitDate: '2026-12-03', comment: null, mine: false },
    ],
  },
)
const clinic = detailOf({ id: 2, name: 'Posto de Saúde', category: 'HEALTH', latitude: -8.051, longitude: -34.9 })
const farAway = detailOf({ id: 3, name: 'Museu Paulista', category: 'CULTURE_AND_LEISURE', latitude: -23.55, longitude: -46.63 })

const rows = async () => within(await screen.findByRole('list', { name: 'Lugares próximos' })).getAllByRole('button').map((row) => row.textContent)
const row = (name: string) => screen.getByRole('button', { name: new RegExp(`^${name}:`) })
const marker = (name: string) => screen.getByAltText(name)
const position = () => screen.getByRole('status', { name: 'Posição do mapa' }).textContent
const map = () => screen.queryByRole('region', { name: 'Mapa dos lugares próximos' })
const cityField = () => screen.getByLabelText('Ir para uma cidade, bairro ou endereço')

test('shows only the places near the person, nearest first, on the map and in the list', async () => {
  stubPlacesApi([farAway, bakery, clinic])

  renderPage()

  await waitFor(async () => expect(await rows()).toEqual(['Posto de Saúde: Ainda sem avaliação', 'Padaria da Esquina: Sim']))
  expect(marker('Posto de Saúde')).toBeTruthy()
  expect(marker('Padaria da Esquina')).toBeTruthy()
  expect(screen.queryByAltText('Museu Paulista')).toBeNull()
  expect(position()).toBe('Mapa na sua localização aproximada.')
})

test.each([
  ['4.9 km', 0.044, true],
  ['5.1 km', 0.046, false],
])('a place at %s: nearby is %s degrees, listed %s', async (_distance, degrees, listed) => {
  stubPlacesApi([{ ...clinic, latitude: home.latitude + degrees }])

  renderPage()

  if (listed) {
    expect(await rows()).toHaveLength(1)
  } else {
    expect(await screen.findByText('Nenhum lugar cadastrado por perto ainda.')).toBeTruthy()
  }
})

test('the criterion changes the markers and the list together', async () => {
  stubPlacesApi([bakery, clinic])
  renderPage()
  await screen.findByText('Ainda sem avaliação')

  expect(marker('Padaria da Esquina').getAttribute('src')).toBe('/identidade/marcadores/sim.svg')
  expect(marker('Posto de Saúde').getAttribute('src')).toBe('/identidade/marcadores/lugar-sem-avaliacao.svg')

  await userEvent.click(screen.getByRole('button', { name: 'Banheiro' }))
  expect(marker('Padaria da Esquina').getAttribute('src')).toBe('/identidade/marcadores/nao.svg')
  expect(row('Padaria da Esquina').textContent).toBe('Padaria da Esquina: Não')
  expect(row('Padaria da Esquina').querySelector('img')!.getAttribute('src')).toContain('nao.svg')
  expect(screen.getByRole('button', { name: 'Banheiro' }).getAttribute('aria-pressed')).toBe('true')

  await userEvent.click(screen.getByRole('button', { name: 'Circulação' }))
  expect(marker('Padaria da Esquina').getAttribute('src')).toBe('/identidade/marcadores/nao-sei.svg')
  expect(row('Padaria da Esquina').textContent).toBe('Padaria da Esquina: Sem informação')
})

test('a row opens the three criteria, names the marker, and closes again', async () => {
  stubPlacesApi([bakery, clinic])
  renderPage()
  await screen.findByText('Ainda sem avaliação')
  expect(row('Padaria da Esquina').getAttribute('aria-expanded')).toBe('false')

  await userEvent.click(row('Padaria da Esquina'))

  expect(row('Padaria da Esquina').getAttribute('aria-expanded')).toBe('true')
  const detail = row('Padaria da Esquina').closest('li')!
  expect(within(detail).getAllByRole('listitem').map((result) => result.textContent)).toEqual([
    'Entrada: Sim (70% favorável, 5 respostas)',
    'Banheiro: Não (0% favorável, 2 respostas)',
    'Circulação: Sem informação',
  ])
  expect(detail.textContent).toContain('Comida e bebida')
  expect(detail.textContent).toContain('Última visita: 03/12/2026')
  expect(document.querySelector('.leaflet-tooltip')?.textContent).toBe('Padaria da Esquina')

  await userEvent.click(row('Padaria da Esquina'))
  expect(row('Padaria da Esquina').getAttribute('aria-expanded')).toBe('false')
  expect(screen.queryByText(/Última visita/)).toBeNull()
})

test('a place whose detail fails still appears, and opening it tries again', async () => {
  const fetchMock = stubPlacesApi([bakery])
  const answer = fetchMock.getMockImplementation()!
  let failures = 1
  fetchMock.mockImplementation(async (url) => (url === '/api/places/1' && failures-- > 0 ? new Response('', { status: 500 }) : answer(url)))
  renderPage()
  expect(await screen.findByText('Não carregou')).toBeTruthy()

  await userEvent.click(row('Padaria da Esquina'))

  await waitFor(() => expect(row('Padaria da Esquina').textContent).toBe('Padaria da Esquina: Sim'))
})

test('shows 5 places at a time, and only asks the detail of those', async () => {
  const many = Array.from({ length: 7 }, (_, i) => detailOf({ ...clinic, id: i + 1, name: `Lugar ${i + 1}` }))
  const fetchMock = stubPlacesApi([...many, farAway])
  renderPage()

  expect(await rows()).toHaveLength(5)
  expect(fetchMock).toHaveBeenCalledTimes(1 + 5)

  await userEvent.click(screen.getByRole('button', { name: 'Mostrar mais lugares' }))
  expect(await rows()).toHaveLength(7)
  expect(fetchMock).toHaveBeenCalledTimes(1 + 7)
  expect(screen.queryByRole('button', { name: 'Mostrar mais lugares' })).toBeNull()
})

test.each([
  ['denied', 'A localização está bloqueada no navegador. Libere para este site ou busque sua cidade.'],
  ['unavailable', 'Não foi possível descobrir sua localização. Busque sua cidade.'],
] as const)('with the location %s, says so and shows no map of somewhere else', async (answer, text) => {
  stubLocation(answer)
  stubPlacesApi([bakery])

  renderPage()

  await waitFor(() => expect(position()).toBe(text))
  await waitFor(() => expect(screen.getByRole('status', { name: 'Lugares' }).textContent).toBe(''))
  expect(map()).toBeNull()
  expect(screen.getByText('Permita a localização ou busque seu bairro para ver o mapa.')).toBeTruthy()
})

test('asks for the location again with the button', async () => {
  stubLocation('denied')
  stubPlacesApi([bakery])
  renderPage()
  await waitFor(() => expect(position()).toContain('bloqueada'))

  stubLocation(home)
  await userEvent.click(screen.getByRole('button', { name: 'Usar minha localização' }))

  expect(await rows()).toHaveLength(1)
  expect(position()).toBe('Mapa na sua localização aproximada.')
})

test('goes to the searched city, by keyboard, and marks the person only where they are', async () => {
  searchMock.mockResolvedValue([{ id: 1, label: 'São Paulo', latitude: -23.55, longitude: -46.63 }])
  stubPlacesApi([bakery, farAway])
  renderPage()
  await rows()
  expect(map()!.querySelectorAll('path.leaflet-interactive, svg path')).toHaveLength(1)

  await userEvent.type(cityField(), 'São Paulo{Enter}')

  await waitFor(() => expect(position()).toBe('Mapa em: São Paulo'))
  expect(await rows()).toEqual([expect.stringContaining('Museu Paulista')])
  expect(map()!.querySelectorAll('svg path')).toHaveLength(0)
})

test('a new search starts again: first places only, and none open', async () => {
  searchMock.mockResolvedValue([{ id: 1, label: 'Recife', ...home }])
  stubPlacesApi(Array.from({ length: 7 }, (_, i) => detailOf({ ...clinic, id: i + 1, name: `Lugar ${i + 1}` })))
  renderPage()
  await rows()
  await userEvent.click(screen.getByRole('button', { name: 'Mostrar mais lugares' }))
  await userEvent.click(row('Lugar 1'))

  await userEvent.type(cityField(), 'Recife{Enter}')

  await waitFor(async () => expect(await rows()).toHaveLength(5))
  expect(row('Lugar 1').getAttribute('aria-expanded')).toBe('false')
})

test('a searched city shows all its places, even far from its center, but none outside it', async () => {
  const area = { south: -8.5, north: -7.9, west: -35.2, east: -34.8 }
  searchMock.mockResolvedValue([{ id: 1, label: 'Recife', ...home, area }])
  stubPlacesApi([
    { ...clinic, id: 4, name: 'Dentro', latitude: -8.3 },
    { ...clinic, id: 5, name: 'Fora', latitude: -7.8 },
    { ...clinic, id: 6, name: 'Longe demais', latitude: -8.51 + 0.01 },
  ])
  renderPage()

  await userEvent.type(cityField(), 'Recife{Enter}')

  // "Longe demais" is on the edge of the area, about 50.04 km from the center
  expect(await rows()).toEqual([expect.stringContaining('Dentro')])
})

describe('on a map with a real size', () => {
  beforeEach(() => {
    vi.spyOn(HTMLElement.prototype, 'clientWidth', 'get').mockReturnValue(500)
    vi.spyOn(HTMLElement.prototype, 'clientHeight', 'get').mockReturnValue(300)
  })
  afterEach(() => {
    vi.restoreAllMocks()
  })

  const offset = (name: string) => marker(name).style.transform.match(/-?\d+/g)!.slice(1, 3).map(Number)

  test('opens with every listed place in view', async () => {
    stubPlacesApi([bakery, clinic, { ...clinic, id: 8, name: 'Praça', latitude: -8.02, longitude: -34.92 }])
    renderPage()
    await rows()

    for (const name of ['Padaria da Esquina', 'Posto de Saúde', 'Praça']) {
      const [x, y] = offset(name)
      expect(x).toBeGreaterThan(0)
      expect(x).toBeLessThan(500)
      expect(y).toBeGreaterThan(0)
      expect(y).toBeLessThan(300)
    }
  })

  test('a marker opens its row and takes the focus there', async () => {
    stubPlacesApi([bakery, clinic])
    renderPage()
    await screen.findByText('Ainda sem avaliação')

    await userEvent.click(marker('Padaria da Esquina'))

    expect(row('Padaria da Esquina').getAttribute('aria-expanded')).toBe('true')
    expect(document.activeElement).toBe(row('Padaria da Esquina'))
  })

  test.each([['Enter', '{Enter}'], ['Space', ' ']])('a marker opens its row with %s too', async (_name, key) => {
    stubPlacesApi([bakery, clinic])
    renderPage()
    await screen.findByText('Ainda sem avaliação')

    marker('Padaria da Esquina').focus()
    await userEvent.keyboard(key)

    expect(row('Padaria da Esquina').getAttribute('aria-expanded')).toBe('true')
    expect(document.activeElement).toBe(row('Padaria da Esquina'))
  })

  test('every nearby place has a marker, and one outside the first 5 joins the list when chosen', async () => {
    const many = Array.from({ length: 8 }, (_, i) => detailOf({ ...clinic, id: i + 1, name: `Lugar ${i + 1}`, latitude: -8.051 - i / 1000 }))
    stubPlacesApi(many)
    renderPage()
    expect(await rows()).toHaveLength(5)

    await userEvent.click(marker('Lugar 7'))

    expect(await rows()).toHaveLength(6)
    expect(document.activeElement).toBe(row('Lugar 7'))
    expect(row('Lugar 7').getAttribute('aria-expanded')).toBe('true')
  })

  // Shift and an arrow move the map 240 px
  async function press(keyCode: number, times = 1) {
    fireEvent.focus(map()!)
    for (let i = 0; i < times; i++) {
      fireEvent.keyDown(map()!, { keyCode, shiftKey: true })
      await act(() => new Promise((resolve) => setTimeout(resolve, 350)))
    }
  }
  const RIGHT = 39

  test('the person can go anywhere, and the list follows what they are looking at', async () => {
    // At zoom 15, 500 px are about 0.021 degrees: "Porto" only comes into view after moving
    const port = { ...clinic, id: 9, name: 'Porto', longitude: -34.9 + 0.1 }
    stubPlacesApi([clinic, port])
    renderPage()
    await waitFor(async () => expect(await rows()).toEqual(['Posto de Saúde: Ainda sem avaliação']))

    await press(RIGHT, 3)
    expect(screen.queryByRole('list', { name: 'Lugares próximos' })).toBeNull()
    expect(screen.getByRole('status', { name: 'Lugares' }).textContent).toBe('Nenhum lugar cadastrado nesta área do mapa.')

    await press(RIGHT, 7)
    expect(await rows()).toEqual([expect.stringContaining('Porto')])
    expect(position()).toBe('A lista mostra os lugares desta área do mapa.')

    await userEvent.click(screen.getByRole('button', { name: 'Usar minha localização' }))
    await waitFor(async () => expect(await rows()).toEqual(['Posto de Saúde: Ainda sem avaliação']))
  })

  // In view after moving 720 px to the right
  const east = { ...clinic, id: 9, name: 'Porto', longitude: -34.9 + 0.031 }
  // How far the map was moved. Framing the places again takes it back to 0.
  const moved = () => map()!.querySelector<HTMLElement>('.leaflet-map-pane')!.style.transform

  // The list of places stays open until the test answers it
  function holdPlaces() {
    const answers: ((response: Response) => void)[] = []
    const fetchMock = stubPlacesApi([clinic, east])
    const answer = fetchMock.getMockImplementation()!
    fetchMock.mockImplementation((url) => (url === '/api/places' ? new Promise((resolve) => answers.push(resolve)) : answer(url)))
    return {
      succeed: async (index: number) => act(async () => answers[index](await answer('/api/places'))),
      fail: async (index: number) => act(async () => answers[index](new Response('', { status: 500 }))),
    }
  }

  test('places that arrive after the person moved the map do not pull it back', async () => {
    const places = holdPlaces()
    renderPage()
    await waitFor(() => expect(map()).toBeTruthy())
    await press(RIGHT, 3)

    await places.succeed(0)

    expect(await rows()).toEqual([expect.stringContaining('Porto')])
    expect(moved()).toBe('translate3d(-720px, 0px, 0px)')
  })

  test('places that arrive during the first move do not pull the map back either', async () => {
    const places = holdPlaces()
    renderPage()
    await waitFor(() => expect(map()).toBeTruthy())
    fireEvent.focus(map()!)
    fireEvent.keyDown(map()!, { keyCode: RIGHT, shiftKey: true })

    await places.succeed(0)
    await act(() => new Promise((resolve) => setTimeout(resolve, 350)))

    expect(moved()).toBe('translate3d(-240px, 0px, 0px)')
    expect(position()).toBe('A lista mostra os lugares desta área do mapa.')
  })

  test('places that arrive after the window changed size do not move the map', async () => {
    const places = holdPlaces()
    renderPage()
    await waitFor(() => expect(map()).toBeTruthy())
    vi.spyOn(HTMLElement.prototype, 'clientWidth', 'get').mockReturnValue(300)
    fireEvent(window, new Event('resize'))
    await waitFor(() => expect(position()).toBe('A lista mostra os lugares desta área do mapa.'))
    const resized = moved()
    expect(resized).not.toBe('translate3d(0px, 0px, 0px)')

    await places.succeed(0)

    expect(moved()).toBe(resized)
  })

  test('trying again after an error keeps the map where the person left it', async () => {
    const places = holdPlaces()
    renderPage()
    await waitFor(() => expect(map()).toBeTruthy())
    await places.fail(0)
    await press(RIGHT, 3)

    await userEvent.click(screen.getByRole('button', { name: 'Tentar novamente' }))
    await places.succeed(1)

    expect(await rows()).toEqual([expect.stringContaining('Porto')])
    expect(moved()).toBe('translate3d(-720px, 0px, 0px)')
  })

  test('asking for the location frames the places again, even after moving the map', async () => {
    const places = holdPlaces()
    renderPage()
    await waitFor(() => expect(map()).toBeTruthy())
    await press(RIGHT, 3)
    await userEvent.click(screen.getByRole('button', { name: 'Usar minha localização' }))

    await places.succeed(0)

    await waitFor(async () => expect(await rows()).toHaveLength(2))
    for (const name of ['Posto de Saúde', 'Porto']) {
      const [x] = offset(name)
      expect(x).toBeGreaterThan(0)
      expect(x).toBeLessThan(500)
    }
  })

  test('a location that arrives after the person moved the map does not pull it back', async () => {
    const getCurrentPosition = stubLocation('waiting')
    searchMock.mockResolvedValue([{ id: 1, label: 'São Paulo', latitude: -23.55, longitude: -46.63 }])
    stubPlacesApi([clinic, farAway])
    renderPage()
    await userEvent.type(cityField(), 'São Paulo{Enter}')
    await rows()
    await userEvent.click(screen.getByRole('button', { name: 'Usar minha localização' }))

    await press(RIGHT, 3)
    await act(async () => getCurrentPosition.mock.calls[1][0]({ coords: home } as GeolocationPosition))

    expect(screen.queryByRole('list', { name: 'Lugares próximos' })).toBeNull()
    expect(position()).toBe('A lista mostra os lugares desta área do mapa.')
  })

  test('finds places on the other side of the 180 degree line', async () => {
    stubLocation({ latitude: 0, longitude: 179.97 })
    stubPlacesApi([{ ...clinic, latitude: 0, longitude: -179.98 }])
    renderPage()
    await screen.findByText('Nenhum lugar cadastrado por perto ainda.')

    await press(RIGHT, 5)

    expect(await rows()).toHaveLength(1)
  })

  test('zooming out brings more places in, nearest to the middle first', async () => {
    const farther = { ...clinic, id: 9, name: 'Porto', longitude: -34.9 + 0.05 }
    stubPlacesApi([farther, clinic, farAway])
    renderPage()
    await rows()

    for (let i = 0; i < 3; i++) {
      await userEvent.click(screen.getByRole('button', { name: 'Afastar' }))
      await act(() => new Promise((resolve) => setTimeout(resolve, 350)))
    }

    expect(await rows()).toEqual([expect.stringContaining('Posto de Saúde'), expect.stringContaining('Porto')])
    expect(position()).toBe('A lista mostra os lugares desta área do mapa.')
  })
})

test('a location that arrives after the search does not take the person away from it', async () => {
  const getCurrentPosition = stubLocation('waiting')
  searchMock.mockResolvedValue([{ id: 1, label: 'São Paulo', latitude: -23.55, longitude: -46.63 }])
  stubPlacesApi([bakery, farAway])
  renderPage()
  expect(position()).toBe('Procurando sua localização…')
  await userEvent.type(cityField(), 'São Paulo{Enter}')
  await waitFor(() => expect(position()).toBe('Mapa em: São Paulo'))

  await act(async () => getCurrentPosition.mock.calls[0][0]({ coords: home } as GeolocationPosition))

  expect(position()).toBe('Mapa em: São Paulo')
  expect(await rows()).toEqual([expect.stringContaining('Museu Paulista')])
})

test('says when the city was not found, and when the search fails', async () => {
  stubPlacesApi([])
  renderPage()

  searchMock.mockResolvedValueOnce([])
  await userEvent.type(cityField(), 'xyz{Enter}')
  await waitFor(() => expect(position()).toBe('Nada encontrado. Tente com a cidade e o estado.'))

  searchMock.mockRejectedValueOnce(new TypeError('Failed to fetch'))
  await userEvent.type(cityField(), '{Enter}')
  await waitFor(() => expect(position()).toBe('Não foi possível buscar agora. Tente de novo em instantes.'))
})

test('shows the map with the OpenStreetMap attribution even when the places fail to load', async () => {
  vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))

  renderPage()

  await screen.findByRole('alert')
  const link = await screen.findByRole('link', { name: 'OpenStreetMap' })
  expect(link.getAttribute('href')).toBe('https://www.openstreetmap.org/copyright')
})

test.each([
  ['empty', [], 'Nenhum lugar cadastrado por perto ainda.'],
  ['ready', [bakery], /^Padaria da Esquina:/],
])('shows the OpenStreetMap attribution in the %s state', async (_state, answer, text) => {
  vi.stubGlobal('fetch', vi.fn(async (url: string) => Response.json(url === '/api/places' ? answer : bakery)))

  renderPage()
  await screen.findByText(text)

  expect(screen.getByRole('link', { name: 'OpenStreetMap' })).toBeTruthy()
})

test('names the focusable map so screen readers can tell what it is', async () => {
  vi.stubGlobal('fetch', vi.fn().mockReturnValue(new Promise(() => {})))

  renderPage()

  const map = await screen.findByRole('region', { name: 'Mapa dos lugares próximos' })
  expect(map.classList.contains('leaflet-container')).toBe(true)
  expect(map.getAttribute('tabindex')).toBe('0')
})

test('keeps keyboard focus on the page when the retry button goes away', async () => {
  vi.stubGlobal('fetch', vi.fn().mockRejectedValueOnce(new TypeError('Failed to fetch')).mockReturnValue(new Promise(() => {})))

  renderPage()
  await userEvent.click(await screen.findByRole('button', { name: 'Tentar novamente' }))

  expect(document.activeElement).toBe(screen.getByRole('heading', { level: 1 }))
})

test('announces loading and the empty list through the same status element', async () => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('[]')))

  renderPage()
  const status = screen.getByRole('status', { name: 'Lugares' })
  expect(status.textContent).toBe('Carregando lugares…')

  await screen.findByText('Nenhum lugar cadastrado por perto ainda.')
  expect(screen.getByRole('status', { name: 'Lugares' })).toBe(status)
  expect(status.textContent).toBe('Nenhum lugar cadastrado por perto ainda.')
})

test('leaves the status empty when there are places', async () => {
  stubPlacesApi([bakery])

  renderPage()
  await rows()

  expect(screen.getByRole('status', { name: 'Lugares' }).textContent).toBe('')
})

test('leaves the status empty when loading fails', async () => {
  vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))

  renderPage()
  await screen.findByRole('alert')

  expect(screen.getByRole('status', { name: 'Lugares' }).textContent).toBe('')
})
