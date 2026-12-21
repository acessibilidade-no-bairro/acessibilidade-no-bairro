import { cleanup, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterAll, afterEach, beforeAll, expect, test, vi } from 'vitest'
import { routes } from './routes'

beforeAll(() => {
  vi.stubGlobal('scrollTo', () => {})
  // the map page fetches on arrival: leave it loading instead of calling a real network
  vi.stubGlobal('fetch', () => new Promise(() => {}))
})
afterEach(cleanup)
afterAll(() => vi.unstubAllGlobals())

function renderAt(path: string) {
  render(<RouterProvider router={createMemoryRouter(routes, { initialEntries: [path] })} />)
}

function demo() {
  return within(screen.getByRole('group', { name: /filtro por critério/i }))
}

test('changing the filter changes the answers of the places', async () => {
  renderAt('/')
  const bookshop = () => demo().getByText(/Livraria do Largo/).textContent
  expect(bookshop()).toContain('Parcial')

  await userEvent.click(demo().getByRole('button', { name: 'Banheiro' }))

  expect(bookshop()).toContain('Não')
  expect(demo().getByRole('button', { name: 'Banheiro' }).getAttribute('aria-pressed')).toBe('true')
  expect(demo().getByRole('button', { name: 'Entrada' }).getAttribute('aria-pressed')).toBe('false')
})

test('the "Ver o mapa" button leads to the map page', async () => {
  renderAt('/')
  await userEvent.click(screen.getByRole('link', { name: 'Ver o mapa' }))
  expect(screen.getByRole('heading', { level: 1 }).textContent).toBe('Lugares próximos')
})

test('the header leads to the sign up form, and it leads to the sign in form', async () => {
  renderAt('/')
  await userEvent.click(within(screen.getByRole('banner')).getByRole('link', { name: 'Criar conta' }))
  expect(screen.getByRole('heading', { level: 1 }).textContent).toBe('Criar conta')
  expect(screen.getByLabelText('Nome')).toBeTruthy()

  await userEvent.click(within(screen.getByRole('main')).getByRole('link', { name: 'Entrar' }))
  expect(screen.getByRole('heading', { level: 1 }).textContent).toBe('Entrar')
  expect(screen.getByLabelText('Senha')).toBeTruthy()
})

test('unknown address shows the not found page', () => {
  renderAt('/does-not-exist')
  expect(screen.getByRole('heading', { level: 1 }).textContent).toBe('Página não encontrada')
})
