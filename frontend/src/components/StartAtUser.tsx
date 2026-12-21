import { type RefObject, useEffect } from 'react'
import { useMap } from 'react-leaflet'
import { NEARBY_ZOOM } from '../map/defaultView'
import { locateUser } from '../map/userLocation'

type Props = {
  // True once something decided where the map is: from then on it is not moved by itself
  settledRef: RefObject<boolean>
}

// Goes inside a map, and opens it where the person is. If they already moved the map while the browser
// was asking for permission, the map stays where they left it.
export function StartAtUser({ settledRef }: Props) {
  const map = useMap()

  useEffect(() => {
    if (settledRef.current) return
    let active = true
    const container = map.getContainer()
    const settle = () => {
      settledRef.current = true
    }
    const events = ['pointerdown', 'wheel', 'keydown'] as const
    events.forEach((name) => container.addEventListener(name, settle, { passive: true }))

    void locateUser().then((result) => {
      if (!active || settledRef.current) return
      if ('position' in result) {
        settledRef.current = true
        map.setView(result.position, NEARBY_ZOOM)
      }
    })
    return () => {
      active = false
      events.forEach((name) => container.removeEventListener(name, settle))
    }
  }, [map, settledRef])

  return null
}
