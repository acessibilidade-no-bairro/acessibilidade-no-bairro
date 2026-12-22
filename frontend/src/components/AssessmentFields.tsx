import { type Answer, answers, type Criterion, criteria, icon } from '../assessment'
import { COMMENT_MAX, today, type AssessmentDraft } from '../assessmentForm'
import { TextField } from './TextField'

type Props = {
  value: AssessmentDraft
  // field = id of the input that changed, the same id the errors use
  onChange: (value: AssessmentDraft, field: string) => void
  errorFor: (field: string) => string | undefined
}

export function AssessmentFields({ value, onChange, errorFor }: Props) {
  function choose(id: Criterion, answer: Answer) {
    onChange({ ...value, answers: { ...value.answers, [id]: answer } }, id)
  }
  const commentError = errorFor('comment')

  return (
    <>
      {criteria.map(({ id, name, question }) => {
        const error = errorFor(id)
        return (
          <fieldset key={id} className="criterion-field" aria-describedby={error ? `${id}-error` : undefined}>
            <legend>
              <img src={icon.criterion(id)} alt="" />
              <span>
                {name}
                <span className="hint">{question}</span>
              </span>
            </legend>
            {error && <p id={`${id}-error`} className="field-error">{error}</p>}
            <div className="answer-options">
              {(Object.keys(answers) as Answer[]).map((answer, index) => (
                <label key={answer}>
                  {/* The first option has the id of the criterion: the error summary links to it */}
                  <input
                    type="radio"
                    id={index === 0 ? id : `${id}-${answer}`}
                    name={id}
                    value={answer}
                    checked={value.answers[id] === answer}
                    onChange={() => choose(id, answer)}
                  />
                  <img src={icon.state(answer)} alt="" />
                  {answers[answer]}
                </label>
              ))}
            </div>
          </fieldset>
        )
      })}
      <TextField
        id="visit-date"
        label="Data da visita"
        type="date"
        max={today()}
        value={value.visitDate}
        onChange={(visitDate) => onChange({ ...value, visitDate }, 'visit-date')}
        autoComplete="off"
        error={errorFor('visit-date')}
      />
      <div className="field">
        <label htmlFor="comment">Comentário (opcional)</label>
        <p id="comment-hint" className="hint">Até {COMMENT_MAX} caracteres. Não escreva dados pessoais.</p>
        {commentError && <p id="comment-error" className="field-error">{commentError}</p>}
        <textarea
          id="comment"
          rows={3}
          value={value.comment}
          onChange={(event) => onChange({ ...value, comment: event.target.value }, 'comment')}
          aria-invalid={commentError ? true : undefined}
          aria-describedby={commentError ? 'comment-hint comment-error' : 'comment-hint'}
        />
      </div>
    </>
  )
}
