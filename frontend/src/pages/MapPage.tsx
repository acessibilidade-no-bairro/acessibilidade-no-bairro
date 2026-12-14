import { useEffect, useState } from 'react'
import { listAllPlaces } from '../api/places'

export function MapPage() {
  const [places, setPlaces] = useState<unknown[] | null>(null)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    listAllPlaces()
      .then(setPlaces)
      .catch(() => setError('Não foi possível carregar os lugares. Tente novamente mais tarde.'))
  }, [])

  return (
    <section>
      <div className="w">
        <title>Mapa · Acessibilidade no Bairro</title>
        <h1>Mapa</h1>
        {!places && !error && <p role="status">Carregando lugares…</p>}
        {error && <p role="alert">{error}</p>}
        {places && <p>Lugares encontrados: {places.length}</p>}
      </div>
    </section>
  )
}
