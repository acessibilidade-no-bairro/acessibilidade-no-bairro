import { cleanup, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterEach, beforeAll, expect, test, vi } from 'vitest'
import { rotas } from './rotas'

beforeAll(() => {
  vi.stubGlobal('scrollTo', () => {}) // o jsdom não implementa rolagem
})
afterEach(cleanup)

function abrir(caminho: string) {
  render(<RouterProvider router={createMemoryRouter(rotas, { initialEntries: [caminho] })} />)
}

function demo() {
  return within(screen.getByRole('group', { name: /filtro por critério/i }))
}

test('trocar o filtro muda as respostas dos lugares', async () => {
  abrir('/')
  const livraria = () => demo().getByText(/Livraria do Largo/).textContent
  expect(livraria()).toContain('Parcial')

  await userEvent.click(demo().getByRole('button', { name: 'Banheiro' }))

  expect(livraria()).toContain('Não')
  expect(demo().getByRole('button', { name: 'Banheiro' }).getAttribute('aria-pressed')).toBe('true')
  expect(demo().getByRole('button', { name: 'Entrada' }).getAttribute('aria-pressed')).toBe('false')
})

test('o botão "Ver o mapa" leva à página do mapa', async () => {
  abrir('/')
  await userEvent.click(screen.getByRole('link', { name: 'Ver o mapa' }))
  expect(screen.getByRole('heading', { level: 1 }).textContent).toBe('Mapa')
})

test('endereço inexistente mostra página não encontrada', () => {
  abrir('/nao-existe')
  expect(screen.getByRole('heading', { level: 1 }).textContent).toBe('Página não encontrada')
})
