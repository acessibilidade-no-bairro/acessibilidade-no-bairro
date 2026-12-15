import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { SignUpPage } from './SignUpPage'

beforeEach(() => {
  document.cookie = 'XSRF-TOKEN=token' // skips the extra GET for the CSRF token
})

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; max-age=0'
})

const maria = { id: 1, name: 'Maria', email: 'maria@example.com' }

function renderPage() {
  const router = createMemoryRouter(
    [
      { path: '/criar-conta', element: <SignUpPage /> },
      { path: '/', element: <h1>Início</h1> },
    ],
    { initialEntries: ['/criar-conta'] },
  )
  render(<RouterProvider router={router} />)
}

// Fake API: answers each path with the status and body given.
function stubApi(answers: Record<string, { status: number; body?: unknown }>) {
  const fetchMock = vi.fn(async (path: string, _init?: RequestInit) => {
    const answer = answers[path]
    return new Response(JSON.stringify(answer.body ?? {}), { status: answer.status })
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

async function fillAndSubmit(name: string, email: string, password: string) {
  await userEvent.type(screen.getByLabelText('Nome'), name)
  await userEvent.type(screen.getByLabelText('E-mail'), email)
  await userEvent.type(screen.getByLabelText('Senha'), password)
  await userEvent.click(screen.getByRole('button', { name: 'Criar conta' }))
}

test('creates the account, signs in and goes to the home page', async () => {
  const fetchMock = stubApi({
    '/api/auth/register': { status: 201, body: maria },
    '/api/auth/login': { status: 200, body: maria },
  })
  renderPage()

  await fillAndSubmit('Maria', 'maria@example.com', 'segredo123')

  expect(await screen.findByRole('heading', { name: 'Início' })).toBeTruthy()
  expect(fetchMock.mock.calls.map(([path]) => path)).toEqual(['/api/auth/register', '/api/auth/login'])
})

test('shows the problems and moves the focus to them, without calling the API', async () => {
  const fetchMock = stubApi({})
  renderPage()

  await userEvent.click(screen.getByRole('button', { name: 'Criar conta' }))

  const summary = screen.getByRole('region', { name: 'Há 3 problemas' })
  expect(document.activeElement).toBe(summary)
  expect(screen.getByLabelText('Senha').getAttribute('aria-invalid')).toBe('true')
  expect(fetchMock).not.toHaveBeenCalled()
})

test('a problem in the summary takes the focus to its field', async () => {
  stubApi({})
  renderPage()

  await fillAndSubmit('Maria', 'maria@example.com', '1234567')
  await userEvent.click(screen.getByRole('link', { name: 'A senha precisa ter pelo menos 8 caracteres.' }))

  expect(document.activeElement).toBe(screen.getByLabelText('Senha'))
})

test('says when the email already has an account', async () => {
  stubApi({ '/api/auth/register': { status: 409, body: { status: 409 } } })
  renderPage()

  await fillAndSubmit('Maria', 'maria@example.com', 'segredo123')

  const summary = await screen.findByRole('region', { name: 'Há 1 problema' })
  expect(document.activeElement).toBe(summary)
  expect(summary.textContent).toContain('Este e-mail já tem conta')
})

test('says when the API cannot be reached', async () => {
  vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))
  renderPage()

  await fillAndSubmit('Maria', 'maria@example.com', 'segredo123')

  const summary = await screen.findByRole('region', { name: 'Há 1 problema' })
  expect(summary.textContent).toContain('Não foi possível criar a conta agora')
})
