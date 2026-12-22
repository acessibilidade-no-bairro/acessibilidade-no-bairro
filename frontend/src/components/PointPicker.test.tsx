import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useState } from 'react'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { findAddressAt } from '../api/geocoding'
import { stubLocation } from '../testing'
import type { Point } from './PointPicker'

vi.mock('../api/geocoding', () => ({ searchAddress: vi.fn(), findAddressAt: vi.fn() }))
const lookupMock = vi.mocked(findAddressAt)
let PointPicker: typeof import('./PointPicker').PointPicker

beforeEach(async () => {
  // The location found is remembered in a module: a new copy of it for every test
  vi.resetModules()
  ;({ PointPicker } = await import('./PointPicker'))
  stubLocation('denied')
  lookupMock.mockReset().mockResolvedValue('Vale Sul Shopping, São José dos Campos')
})
afterEach(cleanup)

const start = { latitude: -23.5505, longitude: -46.6333 }

function renderPicker() {
  const onPointChange = vi.fn()
  const onAddressChange = vi.fn()

  function Form() {
    const [address, setAddress] = useState('Texto antigo')
    const [point, setPoint] = useState<Point | null>(start)
    return (
      <PointPicker
        id="address"
        address={address}
        onAddressChange={(value) => {
          setAddress(value)
          onAddressChange(value)
        }}
        point={point}
        onPointChange={(value) => {
          setPoint(value)
          onPointChange(value)
        }}
      />
    )
  }

  return { onPointChange, onAddressChange, ...render(<Form />) }
}

const clickMap = (clientX: number) =>
  fireEvent.click(screen.getByRole('region', { name: 'Mapa para marcar o ponto' }), { clientX, clientY: 0 })
const address = () => screen.getByLabelText<HTMLInputElement>('Endereço').value
const status = () => screen.getByRole('status').textContent

// Lookups that stay open until the test answers them
function holdLookups() {
  const answers: ((address: string) => void)[] = []
  lookupMock.mockImplementation(() => new Promise((resolve) => answers.push(resolve)))
  return (index: number, text: string) => act(async () => answers[index](text))
}

test('dragging the marker moves the point', () => {
  const { onPointChange } = renderPicker()
  const marker = screen.getByAltText('Ponto do lugar')

  fireEvent.mouseDown(marker, { clientX: 0, clientY: 0, which: 1 })
  fireEvent.mouseMove(document.body, { clientX: 100, clientY: 0, buttons: 1 })
  fireEvent.mouseUp(document.body, { clientX: 100, clientY: 0 })

  expect(onPointChange).toHaveBeenCalledTimes(1)
  expect(onPointChange.mock.calls[0][0].longitude).toBeGreaterThan(start.longitude)
  expect(onPointChange.mock.calls[0][0].latitude).toBeCloseTo(start.latitude, 3)
})

test('a click past the edge of the world still gives a longitude the API accepts', () => {
  const { onPointChange } = renderPicker()

  // At zoom 17 the whole world is 33,554,432 px wide, so this is 236 degrees to the east
  clickMap(22_000_000)

  expect(onPointChange.mock.calls[0][0].longitude).toBeCloseTo(-170.6, 0)
})

test('shows the address of the point marked on the map', async () => {
  const { onPointChange } = renderPicker()

  clickMap(100)

  expect(await screen.findByDisplayValue('Vale Sul Shopping, São José dos Campos')).toBe(screen.getByLabelText('Endereço'))
  expect(status()).toBe('Ponto marcado perto de: Vale Sul Shopping, São José dos Campos')
  const point = onPointChange.mock.calls[0][0]
  expect(lookupMock.mock.calls[0].slice(0, 2)).toEqual([point.latitude, point.longitude])
})

test('says when there is no address there, and does not keep the address of another point', async () => {
  lookupMock.mockResolvedValue(null)
  renderPicker()

  clickMap(100)

  expect(await screen.findByText(/Não encontramos o endereço, mas você pode cadastrar assim mesmo/)).toBeTruthy()
  expect(address()).toBe('')
})

test('only the last point fills the address, even if the first answer comes later', async () => {
  const answer = holdLookups()
  renderPicker()
  clickMap(100)
  clickMap(200)

  await answer(1, 'Second address')
  await answer(0, 'First address')

  expect(address()).toBe('Second address')
})

test('does not write over what the person types while the address is being looked up', async () => {
  const answer = holdLookups()
  renderPicker()
  clickMap(100)
  await userEvent.type(screen.getByLabelText('Endereço'), '!')

  await answer(0, 'Late address')

  expect(address()).toBe('Texto antigo!')
})

test('does not fill the address after the form is gone', async () => {
  const answer = holdLookups()
  const { onAddressChange, unmount } = renderPicker()
  clickMap(100)
  unmount()

  await answer(0, 'Late address')

  expect(onAddressChange).not.toHaveBeenCalled()
})

test('opens where the person is, without marking a point', async () => {
  stubLocation({ latitude: -8.05, longitude: -34.9 })
  const onPointChange = vi.fn()
  render(<PointPicker id="address" address="" onAddressChange={() => {}} point={null} onPointChange={onPointChange} />)

  const tile = () => document.querySelector<HTMLImageElement>('img.leaflet-tile')!.src
  await vi.waitFor(() => expect(tile()).toContain('/14/'))
  expect(onPointChange).not.toHaveBeenCalled()

  await userEvent.click(screen.getByRole('button', { name: 'Marcar o centro do mapa' }))
  expect(onPointChange.mock.calls[0][0].latitude).toBeCloseTo(-8.05, 3)
})

test('the location button asks for the location, and says when it fails', async () => {
  renderPicker()
  const go = () => userEvent.click(screen.getByRole('button', { name: 'Ir para minha localização' }))

  stubLocation('unavailable')
  await go()
  expect(status()).toContain('Não foi possível descobrir sua localização.')
})
