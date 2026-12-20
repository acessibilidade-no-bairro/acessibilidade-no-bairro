import { useEffect, useRef, useState } from 'react'
import { listAllPlaces, type Place } from '../api/places'
import { PlaceList } from '../components/PlaceList'
import { PlaceMap } from '../components/PlaceMap'

type State = { status: 'loading' } | { status: 'error' } | { status: 'ready'; places: Place[] }

export function MapPage() {
  const [state, setState] = useState<State>({ status: 'loading' })
  const headingRef = useRef<HTMLHeadingElement>(null)

  // Entering 'loading' (first render or retry) is what triggers the fetch
  useEffect(() => {
    if (state.status !== 'loading') return
    let active = true
    listAllPlaces()
      .then((places) => {
        if (active) setState({ status: 'ready', places })
      })
      .catch(() => {
        if (active) setState({ status: 'error' })
      })
    return () => {
      active = false
    }
  }, [state.status])

  function retry() {
    // The button disappears, so move focus before it is lost to the body
    headingRef.current?.focus()
    setState({ status: 'loading' })
  }

  return (
    <section>
      <div className="w">
        <title>Mapa · Acessibilidade no Bairro</title>
        <h1 ref={headingRef} tabIndex={-1}>Mapa</h1>
        {/* Always mounted: screen readers announce changes to a live region, not a new one */}
        <p role="status">
          {state.status === 'loading' && 'Carregando lugares…'}
          {state.status === 'ready' && state.places.length === 0 && 'Nenhum lugar cadastrado ainda.'}
        </p>
        {state.status === 'error' && (
          <>
            <p role="alert">Não foi possível carregar os lugares. Tente novamente mais tarde.</p>
            <button type="button" className="btn retry" onClick={retry}>
              Tentar novamente
            </button>
          </>
        )}
        <PlaceMap places={state.status === 'ready' ? state.places : []} />
        {state.status === 'ready' && state.places.length > 0 && <PlaceList places={state.places} />}
      </div>
    </section>
  )
}
