import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import markerIcon from 'leaflet/dist/images/marker-icon.png'
import { afterEach, expect, test } from 'vitest'
import { PlaceMap } from './PlaceMap'

const bakery = { id: 1, name: 'Padaria da Esquina', category: 'FOOD_AND_DRINK', latitude: -23.55, longitude: -46.63 }

afterEach(() => {
  cleanup()
})

test('uses the bundled marker image even when Leaflet could guess an image folder from its CSS', () => {
  // Without this rule jsdom never reproduces the prefix Leaflet adds in the browser
  const style = document.createElement('style')
  style.textContent = '.leaflet-default-icon-path{background-image:url("/guessed/marker-icon.png")}'
  document.head.append(style)

  render(<PlaceMap places={[bakery]} />)

  expect(screen.getByAltText(bakery.name).getAttribute('src')).toBe(markerIcon)
  style.remove()
})

test('shows the name and category when a marker is opened', async () => {
  render(<PlaceMap places={[bakery]} />)

  await userEvent.click(screen.getByAltText(bakery.name))

  expect(document.querySelector('.leaflet-popup-content')?.textContent).toBe('Padaria da EsquinaComida e bebida')
  expect(screen.getByRole('button', { name: 'Fechar' })).toBeTruthy()
})

test('labels the zoom buttons in Portuguese', () => {
  render(<PlaceMap places={[]} />)

  expect(screen.getByRole('button', { name: 'Aproximar' })).toBeTruthy()
  expect(screen.getByRole('button', { name: 'Afastar' })).toBeTruthy()
})
