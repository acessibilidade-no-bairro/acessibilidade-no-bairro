// Screen labels for the closed list of categories in PRODUCT.md. The list and the map popup both use this.
const labels: Record<string, string> = {
  FOOD_AND_DRINK: 'Comida e bebida',
  HEALTH: 'Saúde',
  EDUCATION: 'Educação',
  SHOPPING: 'Compras',
  PUBLIC_SERVICES: 'Serviços públicos',
  CULTURE_AND_LEISURE: 'Cultura e lazer',
  TRANSPORT: 'Transporte',
  OTHER: 'Outro',
}

export const categories = Object.entries(labels).map(([value, label]) => ({ value, label }))

export function categoryLabel(category: string): string {
  return labels[category] ?? labels.OTHER
}
