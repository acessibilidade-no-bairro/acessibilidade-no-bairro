import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { ApiError, login } from '../api/auth'
import { ErrorSummary, type FormError } from '../components/ErrorSummary'
import { FocusedMessage } from '../components/FocusedMessage'
import { TextField } from '../components/TextField'
import { returnPath } from '../returnPath'

// Only blank fields are checked here, like the API does: any other wrong sign in gets the same 401.
function validate(email: string, password: string): FormError[] {
  const errors: FormError[] = []
  if (!email.trim()) {
    errors.push({ field: 'email', message: 'Informe seu e-mail.' })
  }
  if (!password) {
    errors.push({ field: 'password', message: 'Informe sua senha.' })
  }
  return errors
}

function errorsFromApi(error: unknown): FormError[] {
  // No field on purpose: the message must not tell whether the email or the password was wrong.
  if (error instanceof ApiError && error.status === 401) {
    return [{ message: 'E-mail ou senha incorretos.' }]
  }
  if (error instanceof ApiError && error.status === 429) {
    return [{ message: 'Muitas tentativas de entrar. Tente de novo mais tarde.' }]
  }
  return [{ message: 'Não foi possível entrar agora. Tente de novo em instantes.' }]
}

export function SignInPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const from = returnPath(location.state)
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [errors, setErrors] = useState<FormError[]>([])
  const [sending, setSending] = useState(false)

  const errorFor = (field: string) => errors.find((error) => error.field === field)?.message

  async function submit() {
    if (sending) {
      return
    }
    const found = validate(email, password)
    setErrors(found)
    if (found.length > 0) {
      return
    }

    setSending(true)
    try {
      await login({ email: email.trim(), password })
      navigate(from ?? '/')
    } catch (error) {
      setErrors(errorsFromApi(error))
      setSending(false)
    }
  }

  return (
    <section>
      <div className="w">
        <title>Entrar · Acessibilidade no Bairro</title>
        <h1>Entrar</h1>
        {from && <FocusedMessage>Entre para continuar. O que você preencheu está guardado.</FocusedMessage>}
        <ErrorSummary errors={errors} />
        <form
          className="form"
          noValidate
          onSubmit={(event) => {
            event.preventDefault()
            void submit()
          }}
        >
          <TextField
            id="email"
            label="E-mail"
            type="email"
            value={email}
            onChange={setEmail}
            autoComplete="email"
            error={errorFor('email')}
          />
          <TextField
            id="password"
            label="Senha"
            type="password"
            value={password}
            onChange={setPassword}
            autoComplete="current-password"
            error={errorFor('password')}
          />
          <button className="btn" type="submit">
            {sending ? 'Entrando…' : 'Entrar'}
          </button>
        </form>
        <p>
          Ainda não tem conta? <Link to="/criar-conta" state={location.state}>Criar conta</Link>
        </p>
      </div>
    </section>
  )
}
