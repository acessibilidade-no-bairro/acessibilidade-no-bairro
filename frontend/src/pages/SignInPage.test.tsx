import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { SignInPage } from './SignInPage'

beforeEach(() => {
  document.cookie = 'XSRF-TOKEN=token' // skips the extra GET for the CSRF token
})

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; max-age=0'
})

function renderPage() {
  const router = createMemoryRouter(
    [
      { path: '/entrar', element: <SignInPage /> },
      { path: '/', element: <h1>Início</h1> },
    ],
    { initialEntries: ['/entrar'] },
  )
  render(<RouterProvider router={router} />)
}

function stubApi(status: number, body: unknown) {
  const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify(body), { status }))
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

async function fillAndSubmit(email: string, password: string) {
  await userEvent.type(screen.getByLabelText('E-mail'), email)
  await userEvent.type(screen.getByLabelText('Senha'), password)
  await userEvent.click(screen.getByRole('button', { name: 'Entrar' }))
}

test('signs in and goes to the home page', async () => {
  const fetchMock = stubApi(200, { id: 1, name: 'Maria', email: 'maria@example.com' })
  renderPage()

  await fillAndSubmit('maria@example.com', 'segredo123')

  expect(await screen.findByRole('heading', { name: 'Início' })).toBeTruthy()
  expect(fetchMock.mock.calls[0][0]).toBe('/api/auth/login')
})

test('shows the blank fields and moves the focus to the summary, without calling the API', async () => {
  const fetchMock = stubApi(200, {})
  renderPage()

  await userEvent.click(screen.getByRole('button', { name: 'Entrar' }))

  const summary = screen.getByRole('region', { name: 'Há 2 problemas' })
  expect(document.activeElement).toBe(summary)
  expect(screen.getByLabelText('E-mail').getAttribute('aria-invalid')).toBe('true')
  expect(fetchMock).not.toHaveBeenCalled()
})

test('says the email or password is wrong without telling which one', async () => {
  stubApi(401, { status: 401, detail: 'Invalid email or password' })
  renderPage()

  await fillAndSubmit('maria@example.com', 'wrong-password')

  const summary = await screen.findByRole('region', { name: 'Há 1 problema' })
  expect(document.activeElement).toBe(summary)
  expect(summary.textContent).toContain('E-mail ou senha incorretos.')
  expect(screen.getByLabelText('E-mail').getAttribute('aria-invalid')).toBeNull()
  expect(screen.getByLabelText('Senha').getAttribute('aria-invalid')).toBeNull()
})

test('says to try again later when the sign in is blocked', async () => {
  stubApi(429, { status: 429 })
  renderPage()

  await fillAndSubmit('maria@example.com', 'segredo123')

  const summary = await screen.findByRole('region', { name: 'Há 1 problema' })
  expect(summary.textContent).toContain('Muitas tentativas de entrar. Tente de novo mais tarde.')
})

test('says when the API cannot be reached', async () => {
  vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))
  renderPage()

  await fillAndSubmit('maria@example.com', 'segredo123')

  const summary = await screen.findByRole('region', { name: 'Há 1 problema' })
  expect(summary.textContent).toContain('Não foi possível entrar agora')
})
