import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { ApiError, login, register } from '../api/auth'
import { ErrorSummary, type FormError } from '../components/ErrorSummary'
import { TextField } from '../components/TextField'
import { returnPath } from '../returnPath'

const BCRYPT_MAX_BYTES = 72
const LABELS: Record<string, string> = { name: 'Nome', email: 'E-mail', password: 'Senha' }

// Same rules as the API (backend/README.md), checked here first so the answer comes right away.
function validate(name: string, email: string, password: string): FormError[] {
  const errors: FormError[] = []
  if (!name.trim()) {
    errors.push({ field: 'name', message: 'Informe seu nome.' })
  }
  if (!email.trim()) {
    errors.push({ field: 'email', message: 'Informe seu e-mail.' })
  } else if (!/^[^\s@]+@[^\s@]+$/.test(email.trim())) {
    errors.push({ field: 'email', message: 'Informe um e-mail válido, como nome@exemplo.com.' })
  }
  if (password.length < 8) {
    errors.push({ field: 'password', message: 'A senha precisa ter pelo menos 8 caracteres.' })
  } else if (new TextEncoder().encode(password).length > BCRYPT_MAX_BYTES) {
    errors.push({
      field: 'password',
      message: 'A senha está longa demais. Use até 72 letras sem acento (letra com acento conta 2, emoji conta 4).',
    })
  }
  return errors
}

// The API answers in English, so the message shown comes from the status and the field, not from the API text.
function errorsFromApi(error: unknown): FormError[] {
  if (error instanceof ApiError && error.status === 409) {
    return [{ field: 'email', message: 'Este e-mail já tem conta. Entre com ele ou use outro e-mail.' }]
  }
  if (error instanceof ApiError && error.status === 400 && error.fieldErrors.length > 0) {
    const fields = [...new Set(error.fieldErrors.map((fieldError) => fieldError.field))]
    return fields.map((field) => ({ field, message: `Confira o campo ${LABELS[field] ?? field}.` }))
  }
  return [{ message: 'Não foi possível criar a conta agora. Tente de novo em instantes.' }]
}

export function SignUpPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [errors, setErrors] = useState<FormError[]>([])
  const [sending, setSending] = useState(false)

  const errorFor = (field: string) => errors.find((error) => error.field === field)?.message

  async function submit() {
    if (sending) {
      return
    }
    const found = validate(name, email, password)
    setErrors(found)
    if (found.length > 0) {
      return
    }

    setSending(true)
    const data = { name: name.trim(), email: email.trim(), password }
    try {
      await register(data)
    } catch (error) {
      setErrors(errorsFromApi(error))
      setSending(false)
      return
    }

    // The API does not sign in on sign up, so the page does it right after.
    try {
      await login({ email: data.email, password })
      navigate(returnPath(location.state) ?? '/')
    } catch {
      // The account exists, only the automatic sign in failed: the person can sign in by hand.
      navigate('/entrar', { state: location.state })
    }
  }

  return (
    <section>
      <div className="w">
        <title>Criar conta · Acessibilidade no Bairro</title>
        <h1>Criar conta</h1>
        <ErrorSummary errors={errors} />
        <form
          className="form"
          noValidate
          onSubmit={(event) => {
            event.preventDefault()
            void submit()
          }}
        >
          <TextField id="name" label="Nome" value={name} onChange={setName} autoComplete="name" error={errorFor('name')} />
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
            autoComplete="new-password"
            hint="Pelo menos 8 caracteres."
            error={errorFor('password')}
          />
          <button className="btn" type="submit">
            {sending ? 'Criando conta…' : 'Criar conta'}
          </button>
        </form>
        <p>
          Já tem conta? <Link to="/entrar" state={location.state}>Entrar</Link>
        </p>
      </div>
    </section>
  )
}
