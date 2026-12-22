import type { ApiAnswer } from '../assessment'
import { postJson } from './auth'

export type Place = { id: number; name: string; category: string; latitude: number; longitude: number }

export async function listAllPlaces():Promise<Place[]>{
    const response = await fetch('/api/places');

    if (!response.ok){
        throw new Error("Failed to load places: " + response.status)
    }

    return response.json();
}

export function createPlace(data: Omit<Place, 'id'>): Promise<Place> {
    return postJson('/api/places', data)
}

type ByCriterion<T> = { entrance: T; restroom: T; circulation: T }
export type NewAssessment = ByCriterion<ApiAnswer> & { visitDate: string; comment: string | null }
// percentage is null when nobody answered yes, partial or no
export type PlaceDetail = Place & {
    summary: ByCriterion<{ answers: number; percentage: number | null }>
    assessments: (NewAssessment & { id: number; mine: boolean })[]
}

export async function getPlace(id: number): Promise<PlaceDetail> {
    const response = await fetch(`/api/places/${id}`)
    if (!response.ok) {
        throw new Error("Failed to load place: " + response.status)
    }
    return response.json()
}

export function createAssessment(placeId: number, data: NewAssessment): Promise<unknown> {
    return postJson(`/api/places/${placeId}/assessments`, data)
}
