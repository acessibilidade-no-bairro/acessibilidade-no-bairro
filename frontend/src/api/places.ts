

export async function listAllPlaces():Promise<unknown[]>{
    const response = await fetch('/api/places');

    if (!response.ok){
        throw new Error("Failed to load places: " + response.status)
    }

    return response.json();
}