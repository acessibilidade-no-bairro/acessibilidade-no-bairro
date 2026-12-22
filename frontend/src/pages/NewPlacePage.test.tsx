import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { StrictMode } from 'react'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { findAddressAt, searchAddress } from '../api/geocoding'
import { today } from '../assessmentForm'
import { routes } from '../routes'
import { stubLocation } from '../testing'

vi.mock('../api/geocoding', () => ({ searchAddress: vi.fn(), findAddressAt: vi.fn() }))
const searchMock = vi.mocked(searchAddress)
const lookupMock = vi.mocked(findAddressAt)

const paulista = { id: 7, label: 'Avenida Paulista, 1578, São Paulo', latitude: -23.5615894, longitude: -46.6565585 }
const augusta = { id: 8, label: 'Rua Augusta, São Paulo', latitude: -23.5535, longitude: -46.6547 }
const museum = {
  id: 1,
  name: 'Museu',
  category: 'CULTURE_AND_LEISURE',
  latitude: paulista.latitude,
  longitude: paulista.longitude,
}

beforeEach(() => {
  document.cookie = 'XSRF-TOKEN=token' // skips the extra GET for the CSRF token
  searchMock.mockReset().mockResolvedValue([paulista, augusta])
  lookupMock.mockReset().mockResolvedValue('Rua da Consolação, São Paulo')
  vi.stubGlobal('scrollTo', () => {})
  stubLocation('denied')
})

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  sessionStorage.clear()
  document.cookie = 'XSRF-TOKEN=; max-age=0'
})

// StrictMode as in main.tsx: it runs effects twice, which must not lose the draft
function renderPage() {
  const router = createMemoryRouter(routes, { initialEntries: ['/lugares/novo'] })
  render(
    <StrictMode>
      <RouterProvider router={router} />
    </StrictMode>,
  )
}

function stubApi(...answers: [status: number, body: unknown][]) {
  const fetchMock = vi.fn()
  answers.forEach(([status, body]) => fetchMock.mockResolvedValueOnce(new Response(JSON.stringify(body), { status })))
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

const main = () => within(screen.getByRole('main'))
const submit = () => userEvent.click(main().getByRole('button', { name: 'Cadastrar lugar' }))
const inputValue = (label: string) => screen.getByLabelText<HTMLInputElement>(label).value
const pressed = (name: string) => screen.getByRole('button', { name }).getAttribute('aria-pressed')

async function fillForm() {
  await userEvent.type(screen.getByLabelText('Nome do lugar'), ' Museu ')
  await userEvent.selectOptions(screen.getByLabelText('Categoria'), 'Cultura e lazer')
  await userEvent.type(screen.getByLabelText('Endereço'), 'Avenida Paulista{Enter}')
  await userEvent.click(await screen.findByRole('button', { name: paulista.label }))
  await answerCriteria()
}

const option = (criterion: string, answer: string) =>
  within(screen.getByRole('group', { name: new RegExp(`^${criterion}`) })).getByRole<HTMLInputElement>('radio', { name: answer })

async function answerCriteria() {
  await userEvent.click(option('Entrada e rampa', 'Sim'))
  await userEvent.click(option('Banheiro', 'Parcial'))
  await userEvent.click(option('Circulação interna', 'Não sei'))
}

function sentBody(fetchMock: ReturnType<typeof stubApi>) {
  return JSON.parse(fetchMock.mock.calls[0][1].body)
}

test('registers a place using only the keyboard', async () => {
  const fetchMock = stubApi([201, museum], [201, {}])
  renderPage()
  const user = userEvent.setup()

  screen.getByLabelText('Nome do lugar').focus()
  await user.keyboard('Museu')
  await user.tab()
  await user.selectOptions(document.activeElement!, 'Cultura e lazer')
  await user.tab()
  expect(document.activeElement).toBe(screen.getByLabelText('Endereço'))
  await user.keyboard('Avenida Paulista{Enter}')
  await screen.findByRole('button', { name: paulista.label })
  expect(fetchMock).not.toHaveBeenCalled() // Enter in the address searches, it does not send the form

  await user.tab() // "Buscar endereço"
  await user.tab() // first result
  await user.keyboard('{Enter}')
  expect(screen.getByRole('status').textContent).toBe('Ponto marcado no endereço escolhido.')
  expect(pressed(paulista.label)).toBe('true')
  expect(pressed(augusta.label)).toBe('false')

  for (const [criterion, keys] of [['entrada-rampa', ' '], ['banheiro', ' {ArrowRight}'], ['circulacao', ' {ArrowLeft}']]) {
    for (let i = 0; i < 20 && document.activeElement?.getAttribute('name') !== criterion; i++) {
      await user.tab()
    }
    await user.keyboard(keys)
  }
  const button = main().getByRole('button', { name: 'Cadastrar lugar' })
  for (let i = 0; i < 20 && document.activeElement !== button; i++) {
    await user.tab()
  }
  await user.keyboard('{Enter}')

  expect(await screen.findByRole('heading', { level: 1, name: 'Lugar cadastrado' })).toBeTruthy()
  expect(document.activeElement?.textContent).toBe('Museu já está no mapa, com a sua avaliação.')
  expect(fetchMock.mock.calls[0][0]).toBe('/api/places')
  expect(sentBody(fetchMock)).toEqual({
    name: 'Museu',
    category: 'CULTURE_AND_LEISURE',
    latitude: paulista.latitude,
    longitude: paulista.longitude,
  })
  expect(fetchMock.mock.calls[1][0]).toBe('/api/places/1/assessments')
  expect(JSON.parse(fetchMock.mock.calls[1][1].body)).toEqual({
    entrance: 'YES',
    restroom: 'PARTIAL',
    circulation: 'UNKNOWN',
    visitDate: today(),
    comment: null,
  })
})

test('shows what is missing and moves the focus to the summary, without calling the API', async () => {
  const fetchMock = stubApi()
  renderPage()

  await submit()

  const summary = screen.getByRole('region', { name: 'Há 6 problemas' })
  expect(document.activeElement).toBe(summary)
  for (const label of ['Nome do lugar', 'Categoria', 'Endereço']) {
    expect(screen.getByLabelText(label).getAttribute('aria-invalid')).toBe('true')
  }
  expect(screen.getByRole('group', { name: /^Banheiro/ }).getAttribute('aria-describedby')).toBe('banheiro-error')
  await userEvent.click(within(summary).getByRole('link', { name: /Responda sobre banheiro/ }))
  expect(document.activeElement).toBe(option('Banheiro', 'Sim'))
  await userEvent.click(within(summary).getByRole('link', { name: /Marque onde fica o lugar/ }))
  expect(document.activeElement).toBe(screen.getByLabelText('Endereço'))
  expect(fetchMock).not.toHaveBeenCalled()
})

test('accepts a name of 150 characters and refuses one of 151', async () => {
  const fetchMock = stubApi([201, museum], [201, {}])
  renderPage()
  await fillForm()
  const name = screen.getByLabelText('Nome do lugar')

  fireEvent.change(name, { target: { value: 'a'.repeat(151) } })
  await submit()
  expect(screen.getByRole('region', { name: 'Há 1 problema' }).textContent).toContain('até 150 caracteres')
  expect(fetchMock).not.toHaveBeenCalled()

  fireEvent.change(name, { target: { value: 'a'.repeat(150) } })
  await submit()
  expect(await screen.findByRole('heading', { name: 'Lugar cadastrado' })).toBeTruthy()
})

test('takes the person to sign in when the session expired, and brings back everything they typed', async () => {
  const fetchMock = stubApi([401, { status: 401 }], [200, { id: 1, name: 'Maria', email: 'maria@example.com' }], [201, museum], [201, {}])
  renderPage()
  await fillForm()
  await submit()

  expect(await screen.findByRole('heading', { level: 1, name: 'Entrar' })).toBeTruthy()
  expect(document.activeElement?.textContent).toBe('Entre para continuar. O que você preencheu está guardado.')
  await userEvent.type(screen.getByLabelText('E-mail'), 'maria@example.com')
  await userEvent.type(screen.getByLabelText('Senha'), 'segredo123')
  await userEvent.click(main().getByRole('button', { name: 'Entrar' }))

  expect(await screen.findByRole('heading', { level: 1, name: 'Cadastrar lugar' })).toBeTruthy()
  expect(document.activeElement?.textContent).toContain('O que você preencheu está aqui.')
  expect(inputValue('Nome do lugar')).toBe(' Museu ')
  expect(inputValue('Categoria')).toBe('CULTURE_AND_LEISURE')
  expect(inputValue('Endereço')).toBe('Avenida Paulista')
  expect(screen.getByAltText('Ponto do lugar')).toBeTruthy()
  expect(option('Entrada e rampa', 'Sim').checked).toBe(true)
  expect(option('Banheiro', 'Parcial').checked).toBe(true)

  await submit()
  expect(await screen.findByRole('heading', { name: 'Lugar cadastrado' })).toBeTruthy()
  expect(sentBody(fetchMock).name).toBe('Museu')
  expect(JSON.parse(fetchMock.mock.calls[2][1].body)).toEqual(sentBody(fetchMock))

  // What was typed comes back once, not on every later visit
  cleanup()
  renderPage()
  expect(inputValue('Nome do lugar')).toBe('')
})

test('still knows where to go back when the account is created but the automatic sign in fails', async () => {
  stubApi([401, { status: 401 }], [201, { id: 1, name: 'Maria', email: 'maria@example.com' }], [500, {}])
  renderPage()
  await fillForm()
  await submit()
  await screen.findByRole('heading', { level: 1, name: 'Entrar' })

  await userEvent.click(main().getByRole('link', { name: 'Criar conta' }))
  await userEvent.type(screen.getByLabelText('Nome'), 'Maria')
  await userEvent.type(screen.getByLabelText('E-mail'), 'maria@example.com')
  await userEvent.type(screen.getByLabelText('Senha'), 'segredo123')
  await userEvent.click(main().getByRole('button', { name: 'Criar conta' }))

  expect(await screen.findByText('Entre para continuar. O que você preencheu está guardado.')).toBeTruthy()
})

test('brings the person back after creating an account too', async () => {
  const user = { id: 1, name: 'Maria', email: 'maria@example.com' }
  stubApi([401, { status: 401 }], [201, user], [200, user])
  renderPage()
  await fillForm()
  await submit()
  await screen.findByRole('heading', { level: 1, name: 'Entrar' })

  await userEvent.click(main().getByRole('link', { name: 'Criar conta' }))
  await userEvent.type(screen.getByLabelText('Nome'), 'Maria')
  await userEvent.type(screen.getByLabelText('E-mail'), 'maria@example.com')
  await userEvent.type(screen.getByLabelText('Senha'), 'segredo123')
  await userEvent.click(main().getByRole('button', { name: 'Criar conta' }))

  expect(await screen.findByRole('heading', { level: 1, name: 'Cadastrar lugar' })).toBeTruthy()
  expect(inputValue('Nome do lugar')).toBe(' Museu ')
})

test('points to the field the API refused, once for the two coordinates', async () => {
  const refused = ['name', 'latitude', 'longitude'].map((field) => ({ field, message: 'text of the API' }))
  stubApi([400, { errors: refused }])
  renderPage()
  await fillForm()
  await submit()

  const summary = await screen.findByRole('region', { name: 'Há 2 problemas' })
  expect(summary.textContent).toContain('Confira o campo Nome do lugar.')
  expect(summary.textContent).toContain('Confira o ponto no mapa.')
  expect(summary.textContent).not.toContain('text of the API')
})

test('says when the API fails, keeps the form and lets the person try again', async () => {
  stubApi([500, {}], [201, museum], [201, {}])
  renderPage()
  await fillForm()
  await submit()

  const summary = await screen.findByRole('region', { name: 'Há 1 problema' })
  expect(summary.textContent).toContain('Não foi possível cadastrar o lugar agora')
  expect(inputValue('Nome do lugar')).toBe(' Museu ')

  await submit()
  expect(await screen.findByRole('heading', { name: 'Lugar cadastrado' })).toBeTruthy()
})

test('says when no address was found', async () => {
  searchMock.mockResolvedValue([])
  renderPage()

  await userEvent.type(screen.getByLabelText('Endereço'), 'xyz')
  await userEvent.click(screen.getByRole('button', { name: 'Buscar endereço' }))

  await waitFor(() => expect(screen.getByRole('status').textContent).toContain('Nenhum endereço encontrado'))
})

test('with the search offline, the point can still be marked by keyboard and by click', async () => {
  searchMock.mockRejectedValue(new TypeError('Failed to fetch'))
  lookupMock.mockRejectedValue(new TypeError('Failed to fetch'))
  const fetchMock = stubApi([201, museum], [201, {}])
  renderPage()
  await userEvent.type(screen.getByLabelText('Nome do lugar'), 'Museu')
  await userEvent.selectOptions(screen.getByLabelText('Categoria'), 'Cultura e lazer')
  await userEvent.type(screen.getByLabelText('Endereço'), 'Avenida Paulista{Enter}')
  await answerCriteria()
  await waitFor(() => expect(screen.getByRole('alert').textContent).toContain('Não foi possível buscar agora'))

  screen.getByRole('button', { name: 'Marcar o centro do mapa' }).focus()
  await userEvent.keyboard('{Enter}')
  await waitFor(() => expect(screen.getByRole('status').textContent).toContain('Não encontramos o endereço'))
  expect(inputValue('Endereço')).toBe('')
  expect(screen.getByRole('alert').textContent).toBe('')

  // jsdom gives the map no size, so the default center is at pixel (0, 0): 100 px to the right is east of it
  fireEvent.click(screen.getByRole('region', { name: 'Mapa para marcar o ponto' }), { clientX: 100, clientY: 0 })
  await submit()
  await screen.findByRole('heading', { name: 'Lugar cadastrado' })
  expect(sentBody(fetchMock).latitude).toBeCloseTo(-14.2, 0)
  expect(sentBody(fetchMock).longitude).toBeCloseTo(-43.1, 0)
})

test('changing the address drops the point of the old one, and says so', async () => {
  const fetchMock = stubApi()
  renderPage()
  await fillForm()
  expect(screen.getByAltText('Ponto do lugar')).toBeTruthy()

  await userEvent.type(screen.getByLabelText('Endereço'), ', Recife')

  expect(screen.getByRole('status').textContent).toContain('O endereço mudou, então o ponto foi desmarcado.')
  expect(screen.queryByAltText('Ponto do lugar')).toBeNull()
  expect(pressed(paulista.label)).toBe('false')
  expect(inputValue('Endereço')).toBe('Avenida Paulista, Recife')
  await submit()
  expect(screen.getByRole('region', { name: 'Há 1 problema' }).textContent).toContain('Marque onde fica o lugar')
  expect(fetchMock).not.toHaveBeenCalled()
})

test.each([
  ['picked from the search', () => {}],
  ['marked on the map', () => userEvent.click(screen.getByRole('button', { name: 'Marcar o centro do mapa' }))],
])('a new search that finds nothing leaves no point %s behind', async (_origin, mark) => {
  const fetchMock = stubApi()
  renderPage()
  await fillForm()
  await mark()
  searchMock.mockResolvedValue([])

  await userEvent.click(screen.getByRole('button', { name: 'Buscar endereço' }))

  await waitFor(() => expect(screen.getByRole('status').textContent).toContain('Nenhum endereço encontrado'))
  expect(screen.queryByAltText('Ponto do lugar')).toBeNull()
  await submit()
  expect(fetchMock).not.toHaveBeenCalled()
})

test('a point brought back after signing in is dropped too when the address changes', async () => {
  stubApi([401, { status: 401 }], [200, { id: 1, name: 'Maria', email: 'maria@example.com' }])
  renderPage()
  await fillForm()
  await submit()
  await userEvent.type(await screen.findByLabelText('E-mail'), 'maria@example.com')
  await userEvent.type(screen.getByLabelText('Senha'), 'segredo123')
  await userEvent.click(main().getByRole('button', { name: 'Entrar' }))
  await screen.findByRole('heading', { level: 1, name: 'Cadastrar lugar' })
  expect(screen.getByAltText('Ponto do lugar')).toBeTruthy()

  await userEvent.type(screen.getByLabelText('Endereço'), '!')

  expect(screen.queryByAltText('Ponto do lugar')).toBeNull()
})

test('a point marked on the map stays when the person only adjusts the text', async () => {
  const fetchMock = stubApi([201, museum], [201, {}])
  renderPage()
  await fillForm()
  await userEvent.click(screen.getByRole('button', { name: 'Marcar o centro do mapa' }))
  await screen.findByDisplayValue('Rua da Consolação, São Paulo')

  await userEvent.type(screen.getByLabelText('Endereço'), ', fundos')

  expect(screen.getByAltText('Ponto do lugar')).toBeTruthy()
  await submit()
  await screen.findByRole('heading', { name: 'Lugar cadastrado' })
  expect(sentBody(fetchMock).latitude).toBeCloseTo(paulista.latitude, 3)
})

test('adjusting the point on the map unmarks the address that was picked', async () => {
  const fetchMock = stubApi([201, museum], [201, {}])
  renderPage()
  await fillForm()
  expect(pressed(paulista.label)).toBe('true')

  fireEvent.click(screen.getByRole('region', { name: 'Mapa para marcar o ponto' }), { clientX: 100, clientY: 0 })

  expect(pressed(paulista.label)).toBe('false')
  await submit()
  await screen.findByRole('heading', { name: 'Lugar cadastrado' })
  expect(sentBody(fetchMock).longitude).toBeGreaterThan(paulista.longitude)
})

test('the map page leads to the form', async () => {
  vi.stubGlobal('fetch', () => new Promise(() => {}))
  render(<RouterProvider router={createMemoryRouter(routes, { initialEntries: ['/mapa'] })} />)

  await userEvent.click(screen.getByRole('link', { name: 'Cadastrar lugar' }))

  expect(screen.getByRole('heading', { level: 1, name: 'Cadastrar lugar' })).toBeTruthy()
})

test('the message next to a field goes away once it is fixed, without moving the focus', async () => {
  renderPage()
  await submit()

  await userEvent.type(screen.getByLabelText('Nome do lugar'), 'M')
  expect(document.activeElement).toBe(screen.getByLabelText('Nome do lugar'))
  await userEvent.selectOptions(screen.getByLabelText('Categoria'), 'Compras')
  await userEvent.click(screen.getByRole('button', { name: 'Marcar o centro do mapa' }))

  for (const label of ['Nome do lugar', 'Categoria', 'Endereço']) {
    expect(screen.getByLabelText(label).getAttribute('aria-invalid')).toBeNull()
  }

  await userEvent.clear(screen.getByLabelText('Nome do lugar'))
  await submit()
  expect(screen.getByLabelText('Nome do lugar').getAttribute('aria-invalid')).toBe('true')
})

test('when only the assessment fails, sending again does not register the place twice', async () => {
  const fetchMock = stubApi([201, museum], [500, {}], [201, {}])
  renderPage()
  await fillForm()
  await submit()

  const summary = await screen.findByRole('region', { name: 'Há 1 problema' })
  expect(summary.textContent).toContain('O lugar foi cadastrado, mas a avaliação não foi salva.')
  expect(screen.queryByLabelText('Nome do lugar')).toBeNull()

  await submit()
  expect(await screen.findByRole('heading', { name: 'Lugar cadastrado' })).toBeTruthy()
  expect(fetchMock.mock.calls.map(([url]) => url)).toEqual([
    '/api/places',
    '/api/places/1/assessments',
    '/api/places/1/assessments',
  ])
})

test('a session that expires between the place and the assessment does not register the place twice either', async () => {
  const user = { id: 1, name: 'Maria', email: 'maria@example.com' }
  const fetchMock = stubApi([201, museum], [401, {}], [200, user], [201, {}])
  renderPage()
  await fillForm()
  await submit()
  await userEvent.type(await screen.findByLabelText('E-mail'), 'maria@example.com')
  await userEvent.type(screen.getByLabelText('Senha'), 'segredo123')
  await userEvent.click(main().getByRole('button', { name: 'Entrar' }))

  expect(await screen.findByText(/já está cadastrado. Falta só enviar a avaliação/)).toBeTruthy()
  await submit()

  expect(await screen.findByRole('heading', { name: 'Lugar cadastrado' })).toBeTruthy()
  expect(fetchMock.mock.calls.filter(([url]) => url === '/api/places')).toHaveLength(1)
})

test('an assessment the API already has counts as saved', async () => {
  stubApi([201, museum], [500, {}], [409, {}])
  renderPage()
  await fillForm()
  await submit()
  await screen.findByRole('region', { name: 'Há 1 problema' })
  await submit()

  expect(await screen.findByRole('heading', { name: 'Lugar cadastrado' })).toBeTruthy()
})

test('registering another place starts from an empty form', async () => {
  const fetchMock = stubApi([201, museum], [201, {}], [201, { ...museum, id: 2 }], [201, {}])
  renderPage()
  await fillForm()
  await submit()
  await userEvent.click(await screen.findByRole('button', { name: 'Cadastrar outro lugar' }))

  expect(inputValue('Nome do lugar')).toBe('')
  expect(option('Entrada e rampa', 'Sim').checked).toBe(false)
  await fillForm()
  await submit()
  await screen.findByRole('heading', { name: 'Lugar cadastrado' })
  expect(fetchMock.mock.calls[3][0]).toBe('/api/places/2/assessments')
})
