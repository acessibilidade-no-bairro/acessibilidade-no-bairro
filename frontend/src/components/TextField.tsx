type Props = {
    id: string
    label: string
    value: string
    onChange: (value: string) => void
    autoComplete: string
    type?: 'text' | 'email' | 'password' | 'date'
    max?: string
    hint?: string
    error?: string
}

// Label, hint and error are linked to the input, so a screen reader reads them when the field gets focus.
export function TextField({ id, label, value, onChange, autoComplete, type = 'text', max, hint, error }: Props) {
    const hintId = `${id}-hint`
    const errorId = `${id}-error`
    const describedBy = [hint ? hintId : '', error ? errorId : ''].filter(Boolean).join(' ')

    return (
        <div className="field">
            <label htmlFor={id}>{label}</label>
            {hint && <p id={hintId} className="hint">{hint}</p>}
            {error && <p id={errorId} className="field-error">{error}</p>}
            <input
                id={id}
                name={id}
                type={type}
                max={max}
                autoComplete={autoComplete}
                value={value}
                onChange={(event) => onChange(event.target.value)}
                aria-invalid={error ? true : undefined}
                aria-describedby={describedBy || undefined}
            />
        </div>
    )
}
