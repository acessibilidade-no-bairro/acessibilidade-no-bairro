

export type Place = { id: number; name: string; category: string; latitude: number; longitude: number }

export async function listAllPlaces():Promise<Place[]>{
    const response = await fetch('/api/places');

    if (!response.ok){
        throw new Error("Failed to load places: " + response.status)
    }

    return response.json();
}