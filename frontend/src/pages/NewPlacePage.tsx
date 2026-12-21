import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { ApiError } from '../api/auth'
import { createAssessment, createPlace } from '../api/places'
import { emptyAssessment, toApi, validateAssessment } from '../assessmentForm'
import { categories } from '../categories'
import { AssessmentFields } from '../components/AssessmentFields'
import { ErrorSummary, type FormError } from '../components/ErrorSummary'
import { FocusedMessage } from '../components/FocusedMessage'
import { type Point, PointPicker } from '../components/PointPicker'
import { TextField } from '../components/TextField'
import { clearDraft, readDraft, saveDraft } from '../placeDraft'

const NAME_MAX = 150
// The API field on the left, the input on the screen that fixes it on the right
const FIELDS: Record<string, FormError> = {
  name: { field: 'name', message: 'Confira o campo Nome do lugar.' },
  category: { field: 'category', message: 'Confira o campo Categoria.' },
  latitude: { field: 'address', message: 'Confira o ponto no mapa.' },
  longitude: { field: 'address', message: 'Confira o ponto no mapa.' },
  entrance: { field: 'entrada-rampa', message: 'Confira a resposta sobre entrada e rampa.' },
  restroom: { field: 'banheiro', message: 'Confira a resposta sobre banheiro.' },
  circulation: { field: 'circulacao', message: 'Confira a resposta sobre circulação interna.' },
  visitDate: { field: 'visit-date', message: 'Confira a data da visita.' },
  comment: { field: 'comment', message: 'Confira o comentário.' },
}

// Same rules as the API (backend/README.md), checked here first so the answer comes right away.
function validate(name: string, category: string, point: Point | null): FormError[] {
  const errors: FormError[] = []
  if (!name.trim()) {
    errors.push({ field: 'name', message: 'Informe o nome do lugar.' })
  } else if (name.trim().length > NAME_MAX) {
    errors.push({ field: 'name', message: `O nome pode ter até ${NAME_MAX} caracteres.` })
  }
  if (!category) {
    errors.push({ field: 'category', message: 'Escolha uma categoria.' })
  }
  if (!point) {
    errors.push({ field: 'address', message: 'Marque onde fica o lugar: busque o endereço e escolha um resultado.' })
  }
  return errors
}

// The API answers in English, so the message shown comes from the status and the field, not from the API text.
function errorsFromApi(error: unknown, fallback: string): FormError[] {
  if (error instanceof ApiError && error.status === 400) {
    const known = error.fieldErrors.map(({ field }) => FIELDS[field]).filter(Boolean)
    if (known.length > 0) {
      return [...new Map(known.map((item) => [item.field, item])).values()]
    }
  }
  return [{ message: fallback }]
}

export function NewPlacePage() {
  const navigate = useNavigate()
  const [draft] = useState(readDraft)
  const [name, setName] = useState(draft?.name ?? '')
  const [category, setCategory] = useState(draft?.category ?? '')
  const [address, setAddress] = useState(draft?.address ?? '')
  const [point, setPoint] = useState<Point | null>(draft?.point ?? null)
  const [errors, setErrors] = useState<FormError[]>([])
  const [changed, setChanged] = useState<string[]>([])
  const [sending, setSending] = useState(false)
  const [created, setCreated] = useState(false)
  const [assessment, setAssessment] = useState(() => draft?.assessment ?? emptyAssessment())
  // Set once the place is saved. If only the assessment fails, sending again must not register the place twice.
  const [placeId, setPlaceId] = useState<number | null>(draft?.placeId ?? null)

  // The draft is back on the screen: it must not come back again on a later visit
  useEffect(clearDraft, [])

  // The message next to a field goes away once the person changes it. The summary stays until the next submit:
  // a new list would pull the focus back to the top.
  const errorFor = (field: string) =>
    changed.includes(field) ? undefined : errors.find((error) => error.field === field)?.message
  const markChanged = (field: string) => setChanged((fields) => [...fields, field])

  async function submit() {
    if (sending) {
      return
    }
    const placeErrors = placeId === null ? validate(name, category, point) : []
    const found = [...placeErrors, ...validateAssessment(assessment)]
    setErrors(found)
    setChanged([])
    if (found.length > 0) {
      return
    }

    setSending(true)
    let savedId = placeId
    try {
      if (savedId === null && point) {
        savedId = (await createPlace({ name: name.trim(), category, ...point })).id
        setPlaceId(savedId)
      }
      if (savedId !== null) {
        await createAssessment(savedId, toApi(assessment))
      }
      setCreated(true)
    } catch (error) {
      // An earlier try was saved and only its answer got lost
      if (error instanceof ApiError && error.status === 409) {
        setCreated(true)
        return
      }
      // Not signed in, or the session expired while the person was filling the form
      if (error instanceof ApiError && error.status === 401) {
        saveDraft({ name, category, address, point, assessment, placeId: savedId })
        navigate('/entrar', { state: { from: '/lugares/novo' } })
        return
      }
      setErrors(
        errorsFromApi(
          error,
          savedId === null
            ? 'Não foi possível cadastrar o lugar agora. Tente de novo em instantes.'
            : 'O lugar foi cadastrado, mas a avaliação não foi salva. Envie de novo em instantes.',
        ),
      )
      setChanged([])
      setSending(false)
    }
  }

  function startAnother() {
    setName('')
    setCategory('')
    setAddress('')
    setPoint(null)
    setAssessment(emptyAssessment())
    setPlaceId(null)
    setSending(false)
    setCreated(false)
  }

  if (created) {
    return (
      <section>
        <div className="w">
          <title>Lugar cadastrado · Acessibilidade no Bairro</title>
          <h1>Lugar cadastrado</h1>
          <FocusedMessage>{name.trim()} já está no mapa, com a sua avaliação.</FocusedMessage>
          <div className="acts">
            <Link className="btn" to="/mapa">Ver o mapa</Link>
            <button type="button" className="btn o" onClick={startAnother}>Cadastrar outro lugar</button>
          </div>
        </div>
      </section>
    )
  }

  const categoryError = errorFor('category')

  return (
    <section>
      <div className="w">
        <title>Cadastrar lugar · Acessibilidade no Bairro</title>
        <h1>Cadastrar lugar</h1>
        {draft ? (
          <FocusedMessage>O que você preencheu está aqui. Confira e cadastre o lugar.</FocusedMessage>
        ) : (
          <p className="lead">É preciso ter conta. Se você ainda não entrou, pedimos isso no fim, sem perder o que preencheu.</p>
        )}
        <ErrorSummary errors={errors} />
        <form
          className="form place-form"
          noValidate
          onSubmit={(event) => {
            event.preventDefault()
            void submit()
          }}
        >
          {placeId === null ? (
            <>
          <TextField
            id="name"
            label="Nome do lugar"
            value={name}
            onChange={(value) => {
              setName(value)
              markChanged('name')
            }}
            autoComplete="off"
            error={errorFor('name')}
          />
          <div className="field">
            <label htmlFor="category">Categoria</label>
            {categoryError && <p id="category-error" className="field-error">{categoryError}</p>}
            <select
              id="category"
              value={category}
              onChange={(event) => {
                setCategory(event.target.value)
                markChanged('category')
              }}
              aria-invalid={categoryError ? true : undefined}
              aria-describedby={categoryError ? 'category-error' : undefined}
            >
              <option value="">Escolha uma categoria</option>
              {categories.map(({ value, label }) => (
                <option key={value} value={value}>{label}</option>
              ))}
            </select>
          </div>
          <PointPicker
            id="address"
            address={address}
            onAddressChange={setAddress}
            point={point}
            onPointChange={(picked) => {
              setPoint(picked)
              markChanged('address')
            }}
            error={errorFor('address')}
          />
            </>
          ) : (
            <p className="lead">
              <b>{name.trim()}</b> já está cadastrado. Falta só enviar a avaliação.
            </p>
          )}
          <h2>Como é a acessibilidade</h2>
          <AssessmentFields
            value={assessment}
            onChange={(value, field) => {
              setAssessment(value)
              markChanged(field)
            }}
            errorFor={errorFor}
          />
          <button className="btn" type="submit">
            {sending ? 'Cadastrando…' : 'Cadastrar lugar'}
          </button>
        </form>
      </div>
    </section>
  )
}
