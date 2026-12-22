import { useRef, useState } from 'react'
import { type Address, searchAddress } from '../api/geocoding'

type Props = {
  onFound: (address: Address) => void
  onLocate: () => void
  onMessage: (message: string) => void
}

export function CitySearch({ onFound, onLocate, onMessage }: Props) {
  const [text, setText] = useState('')
  const searchingRef = useRef(false)

  async function search() {
    if (searchingRef.current) return
    if (!text.trim()) {
      onMessage('Digite uma cidade, um bairro ou um endereço.')
      return
    }
    searchingRef.current = true
    onMessage('Buscando…')
    try {
      const [first] = await searchAddress(text)
      if (first) {
        onFound(first)
        onMessage(`Mapa em: ${first.label}`)
      } else {
        onMessage('Nada encontrado. Tente com a cidade e o estado.')
      }
    } catch {
      onMessage('Não foi possível buscar agora. Tente de novo em instantes.')
    } finally {
      searchingRef.current = false
    }
  }

  return (
    <form
      role="search"
      className="field city-search"
      onSubmit={(event) => {
        event.preventDefault()
        void search()
      }}
    >
      <label htmlFor="city">Ir para uma cidade, bairro ou endereço</label>
      <div className="search-row">
        <input id="city" type="text" autoComplete="off" value={text} onChange={(event) => setText(event.target.value)} />
        <button type="submit" className="btn o">Ir</button>
        <button type="button" className="btn o" onClick={onLocate}>Usar minha localização</button>
      </div>
    </form>
  )
}
