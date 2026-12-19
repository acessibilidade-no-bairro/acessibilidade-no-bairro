import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import markerIcon from 'leaflet/dist/images/marker-icon.png'
import { afterEach, expect, onTestFinished, test } from 'vitest'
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
  onTestFinished(() => style.remove())

  render(<PlaceMap places={[bakery]} />)

  expect(screen.getByAltText(bakery.name).getAttribute('src')).toBe(markerIcon)
})

test('shows the name and category when a marker is opened', async () => {
  render(<PlaceMap places={[bakery]} />)

  await userEvent.click(screen.getByAltText(bakery.name))

  expect(document.querySelector('.leaflet-popup-content')?.textContent).toBe('Padaria da EsquinaComida e bebida')
  expect(screen.getByRole('button', { name: 'Fechar' })).toBeTruthy()
})

test('opens on the default view and puts markers at their latitude and longitude', () => {
  const center = { ...bakery, id: 2, name: 'Centro', latitude: -23.5505, longitude: -46.6333 }
  const east = { ...bakery, id: 3, name: 'Leste', latitude: -23.5505, longitude: -46.6233 }

  render(<PlaceMap places={[center, east]} />)

  // jsdom gives the map no size, so the center of the view sits at pixel (0, 0)
  expect(screen.getByAltText('Centro').style.transform).toBe('translate3d(0px, 0px, 0px)')
  expect(screen.getByAltText('Leste').style.transform).toBe('translate3d(29px, 0px, 0px)')
  expect(document.querySelector('img.leaflet-tile')?.getAttribute('src')).toBe(
    'https://tile.openstreetmap.org/12/1517/2323.png',
  )
})

test('labels the zoom buttons in Portuguese', () => {
  render(<PlaceMap places={[]} />)

  expect(screen.getByRole('button', { name: 'Aproximar' })).toBeTruthy()
  expect(screen.getByRole('button', { name: 'Afastar' })).toBeTruthy()
})
