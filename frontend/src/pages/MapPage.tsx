import { useEffect, useState } from 'react'
import { listAllPlaces, type Place } from '../api/places'

type State = { status: 'loading' } | { status: 'error' } | { status: 'ready'; places: Place[] }

export function MapPage() {
  const [state, setState] = useState<State>({ status: 'loading' })

  useEffect(() => {
    listAllPlaces()
      .then((places) => setState({ status: 'ready', places }))
      .catch(() => setState({ status: 'error' }))
  }, [])

  return (
    <section>
      <div className="w">
        <title>Mapa · Acessibilidade no Bairro</title>
        <h1>Mapa</h1>
        {state.status === 'loading' && <p role="status">Carregando lugares…</p>}
        {state.status === 'error' && (
          <p role="alert">Não foi possível carregar os lugares. Tente novamente mais tarde.</p>
        )}
        {state.status === 'ready' && state.places.length === 0 && <p>Nenhum lugar cadastrado ainda.</p>}
        {state.status === 'ready' && state.places.length > 0 && <p>Lugares encontrados: {state.places.length}</p>}
      </div>
    </section>
  )
}
