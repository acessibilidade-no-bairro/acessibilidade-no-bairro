import { expect, test } from 'vitest'
import { categoryLabel } from './categories'

test.each([
  ['FOOD_AND_DRINK', 'Comida e bebida'],
  ['HEALTH', 'Saúde'],
  ['EDUCATION', 'Educação'],
  ['SHOPPING', 'Compras'],
  ['PUBLIC_SERVICES', 'Serviços públicos'],
  ['CULTURE_AND_LEISURE', 'Cultura e lazer'],
  ['TRANSPORT', 'Transporte'],
  ['OTHER', 'Outro'],
])('labels %s as %s', (category, label) => {
  expect(categoryLabel(category)).toBe(label)
})

test('labels a category the screen does not know yet as "Outro"', () => {
  expect(categoryLabel('SOMETHING_NEW')).toBe('Outro')
})
