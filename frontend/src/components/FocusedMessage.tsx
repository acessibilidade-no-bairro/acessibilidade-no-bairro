import { type ReactNode, useEffect, useRef } from 'react'

// Says why the person landed on this page. It takes the focus so a screen reader reads it on arrival.
export function FocusedMessage({ children }: { children: ReactNode }) {
  const ref = useRef<HTMLParagraphElement>(null)

  useEffect(() => ref.current?.focus(), [])

  return (
    <p ref={ref} tabIndex={-1} className="page-message">
      {children}
    </p>
  )
}
