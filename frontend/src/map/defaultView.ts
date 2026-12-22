// Where the map of the registration form opens until the person's location is known: all of Brazil
export const DEFAULT_CENTER: [number, number] = [-14.235, -51.925]
export const DEFAULT_ZOOM = 4
// Zoom of a neighborhood, used around the person or a searched city
export const NEARBY_ZOOM = 14
// How far from the person, or from the searched address, a place still counts as nearby (meters)
export const NEARBY_RADIUS = 5000
// The center of a large city may be far from its places, so all of the city counts, up to this distance
export const CITY_RADIUS = 50_000
