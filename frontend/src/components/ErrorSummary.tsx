import { useEffect, useRef } from 'react'

// field = id of the input with the problem. No field = a problem of the whole form (e.g. API offline).
export type FormError = { field?: string; message: string }

export function ErrorSummary({ errors }: { errors: FormError[] }) {
  const ref = useRef<HTMLElement>(null)

  // Each submit with errors creates a new list, so the focus comes back here every time.
  // The screen reader then reads the title and the list of problems.
  useEffect(() => {
    if (errors.length > 0) {
      ref.current?.focus()
    }
  }, [errors])

  if (errors.length === 0) {
    return null
  }

  return (
    <section ref={ref} tabIndex={-1} aria-labelledby="error-summary-title" className="error-summary">
      <h2 id="error-summary-title">
        {errors.length === 1 ? 'Há 1 problema' : `Há ${errors.length} problemas`}
      </h2>
      <ul>
        {errors.map(({ field, message }) => (
          <li key={message}>
            {field ? (
              <a
                href={`#${field}`}
                onClick={(event) => {
                  event.preventDefault()
                  document.getElementById(field)?.focus()
                }}
              >
                {message}
              </a>
            ) : (
              message
            )}
          </li>
        ))}
      </ul>
    </section>
  )
}
