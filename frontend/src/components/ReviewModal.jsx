import { useEffect, useId, useRef, useState } from 'react'
import { api, errorMessage } from '../api/client'
import Icon from './Icon'
import { Alert, Button } from './ui'

// Form for POST /api/reviews { appointmentId, rating, comment }, in a native <dialog>:
// showModal() keeps the focus inside, Esc closes it and the page behind cannot be clicked.
// The rating is a group of radio buttons, so it also works with the keyboard (arrow keys).

const COMMENT_MAX = 1000

const RATING_LABELS = { 1: 'Foarte slab', 2: 'Slab', 3: 'Acceptabil', 4: 'Bun', 5: 'Excelent' }

const STAR_PATH = 'M12 2.5l2.9 6.1 6.6.8-4.9 4.6 1.3 6.6L12 17.3l-5.9 3.3 1.3-6.6-4.9-4.6 6.6-.8z'

function StarPicker({ value, onChange, invalid, describedBy }) {
  const [hovered, setHovered] = useState(0)
  const name = useId()
  const shown = hovered || value

  return (
    <fieldset aria-describedby={describedBy}>
      <legend className="mb-2 text-sm font-medium">
        Nota <span className="text-brand-600">*</span>
      </legend>
      <div className="flex items-center gap-1" onMouseLeave={() => setHovered(0)}>
        {[1, 2, 3, 4, 5].map((star) => (
          <label
            key={star}
            className="cursor-pointer rounded-xl p-1 has-[:focus-visible]:outline-2 has-[:focus-visible]:outline-offset-2 has-[:focus-visible]:outline-brand-600"
            onMouseEnter={() => setHovered(star)}
          >
            <input
              type="radio"
              name={name}
              value={star}
              checked={value === star}
              onChange={() => onChange(star)}
              aria-invalid={invalid}
              className="sr-only"
            />
            <svg viewBox="0 0 24 24" className={`h-9 w-9 transition sm:h-10 sm:w-10 ${star <= shown ? 'text-amber-400' : 'text-black/15'}`} aria-hidden="true">
              <path d={STAR_PATH} fill="currentColor" />
            </svg>
            <span className="sr-only">
              {star} {star === 1 ? 'stea' : 'stele'} – {RATING_LABELS[star]}
            </span>
          </label>
        ))}
        <span className="ml-2 text-sm font-medium text-muted" aria-hidden="true">
          {shown ? RATING_LABELS[shown] : ''}
        </span>
      </div>
    </fieldset>
  )
}

export default function ReviewModal({ appointment, doctorName, onClose, onSubmitted }) {
  const dialog = useRef(null)
  const [rating, setRating] = useState(0)
  const [comment, setComment] = useState('')
  const [ratingMissing, setRatingMissing] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const titleId = useId()
  const ratingHelpId = useId()
  const commentId = useId()

  useEffect(() => {
    const element = dialog.current
    element?.showModal()
    return () => element?.close()
  }, [])

  function close() {
    if (!submitting) onClose()
  }

  async function submit(event) {
    event.preventDefault()
    if (!rating) {
      setRatingMissing(true)
      return
    }
    setSubmitting(true)
    setError('')
    try {
      const text = comment.trim()
      const { data } = await api.post('/reviews', { appointmentId: appointment.id, rating, comment: text || null })
      onSubmitted(data)
    } catch (submitError) {
      // The backend explains what is wrong (not completed, already reviewed, invalid rating...).
      setError(errorMessage(submitError, 'Recenzia nu a putut fi trimisă. Încearcă din nou.'))
      setSubmitting(false)
    }
  }

  return (
    <dialog
      ref={dialog}
      aria-labelledby={titleId}
      onCancel={(event) => {
        // Esc: close through React, so the parent state stays in sync (and not while sending).
        event.preventDefault()
        close()
      }}
      onClick={(event) => {
        // A click on the dark backdrop (outside the panel) closes the dialog.
        if (event.target === dialog.current) close()
      }}
      className="m-auto w-[calc(100%-2rem)] max-w-lg rounded-3xl bg-white p-0 text-ink shadow-xl backdrop:bg-black/40"
    >
      <form onSubmit={submit} className="space-y-5 p-6 sm:p-8" noValidate>
        <div className="flex items-start justify-between gap-4">
          <div>
            <h2 id={titleId} className="font-display text-2xl">
              Lasă o recenzie
            </h2>
            <p className="mt-1 text-sm text-muted">Cum a fost consultația cu {doctorName}?</p>
          </div>
          <button
            type="button"
            onClick={close}
            disabled={submitting}
            className="grid h-9 w-9 shrink-0 place-items-center rounded-full text-muted hover:bg-black/5"
            aria-label="Închide"
          >
            <Icon name="close" className="h-5 w-5" />
          </button>
        </div>

        <div>
          <StarPicker
            value={rating}
            onChange={(value) => {
              setRating(value)
              setRatingMissing(false)
            }}
            invalid={ratingMissing}
            describedBy={ratingMissing ? ratingHelpId : undefined}
          />
          {ratingMissing && (
            <p id={ratingHelpId} className="mt-1.5 flex items-center gap-1 text-sm text-brand-700">
              <Icon name="alert" className="h-4 w-4 shrink-0" /> Alege o notă de la 1 la 5 stele.
            </p>
          )}
        </div>

        <div>
          <label htmlFor={commentId} className="mb-1.5 block text-sm font-medium">
            Comentariu <span className="font-normal text-muted">(opțional)</span>
          </label>
          <textarea
            id={commentId}
            rows={5}
            maxLength={COMMENT_MAX}
            value={comment}
            onChange={(event) => setComment(event.target.value)}
            placeholder="Spune-le și altor pacienți cum a decurs consultația..."
            aria-describedby={`${commentId}-count`}
            className="w-full resize-y rounded-2xl border border-black/10 bg-white px-4 py-3 text-[15px] placeholder:text-black/35 focus:border-brand-400 focus:ring-4 focus:ring-brand-50 focus:outline-none"
          />
          <p id={`${commentId}-count`} className={`mt-1 text-right text-xs ${comment.length >= COMMENT_MAX ? 'font-semibold text-brand-700' : 'text-muted'}`}>
            {comment.length}/{COMMENT_MAX} caractere
          </p>
        </div>

        {error && <Alert>{error}</Alert>}

        <div className="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
          <Button type="button" variant="ghost" onClick={close} disabled={submitting}>
            Renunță
          </Button>
          <Button type="submit" loading={submitting}>
            Trimite recenzia
          </Button>
        </div>
      </form>
    </dialog>
  )
}
