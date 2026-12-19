import { cleanup, render, screen } from '@testing-library/react'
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
