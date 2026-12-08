import { useCallback, useEffect, useState } from 'react'
import { api, errorMessage } from '../api/client'
import { formatDateRo } from '../utils/dates'
import { Stars } from './RatingStars'
import { Alert, Button, Spinner } from './ui'

// Public list of a doctor's reviews: GET /api/doctors/{id}/reviews?page=&size=
// The backend sends them newest first; "Încarcă mai multe" asks for the next page and appends it.
// Comments are rendered as plain text (React escapes them), never as HTML.

const PAGE_SIZE = 10

function ReviewItem({ review }) {
  return (
    <li className="py-4 first:pt-0 last:pb-0">
      <div className="flex flex-wrap items-center justify-between gap-x-3 gap-y-1">
        <p className="font-semibold">{review.patientName}</p>
        <time dateTime={review.createdAt} className="text-xs text-muted">
          {formatDateRo(review.createdAt)}
        </time>
      </div>
      <p className="mt-1 flex items-center gap-2 text-sm">
        <Stars value={review.rating} />
        <span className="sr-only">Nota {review.rating} din 5</span>
        <span className="text-xs font-semibold text-muted" aria-hidden="true">
          {review.rating}/5
        </span>
      </p>
      {review.comment && <p className="mt-2 text-sm leading-relaxed break-words whitespace-pre-line text-ink">{review.comment}</p>}
    </li>
  )
}

export default function DoctorReviews({ doctorId }) {
  // reviews === null while the first page is loading
  const [state, setState] = useState({ doctorId: null, reviews: null, page: 0, totalPages: 0, totalElements: 0, error: '' })
  const [loadingMore, setLoadingMore] = useState(false)
  const [moreError, setMoreError] = useState('')

  const fetchPage = useCallback(
    (page) => api.get(`/doctors/${doctorId}/reviews`, { params: { page, size: PAGE_SIZE } }).then(({ data }) => data),
    [doctorId],
  )

  useEffect(() => {
    let cancelled = false
    fetchPage(0)
      .then((data) => {
        if (cancelled) return
        setState({ doctorId, reviews: data.content, page: data.page, totalPages: data.totalPages, totalElements: data.totalElements, error: '' })
      })
      .catch((error) => {
        if (cancelled) return
        setState({ doctorId, reviews: [], page: 0, totalPages: 0, totalElements: 0, error: errorMessage(error, 'Nu am putut încărca recenziile.') })
      })
    return () => {
      cancelled = true
    }
  }, [doctorId, fetchPage])

  async function loadMore() {
    setLoadingMore(true)
    setMoreError('')
    try {
      const data = await fetchPage(state.page + 1)
      setState((current) => {
        // A review added meanwhile shifts the pages by one; skip anything already shown.
        const shown = new Set(current.reviews.map((review) => review.id))
        return {
          ...current,
          reviews: [...current.reviews, ...data.content.filter((review) => !shown.has(review.id))],
          page: data.page,
          totalPages: data.totalPages,
          totalElements: data.totalElements,
        }
      })
    } catch (error) {
      setMoreError(errorMessage(error, 'Nu am putut încărca mai multe recenzii.'))
    } finally {
      setLoadingMore(false)
    }
  }

  if (state.doctorId !== doctorId || state.reviews === null) {
    return (
      <div className="flex items-center justify-center gap-3 py-8 text-sm text-muted">
        <Spinner className="h-6 w-6 border-2" /> Se încarcă recenziile...
      </div>
    )
  }

  if (state.error) {
    return <Alert>{state.error}</Alert>
  }

  if (state.reviews.length === 0) {
    return <p className="rounded-2xl bg-canvas px-4 py-6 text-center text-sm text-muted">Acest medic nu are încă recenzii.</p>
  }

  const hasMore = state.page + 1 < state.totalPages

  return (
    <div>
      <ul className="divide-y divide-black/5">
        {state.reviews.map((review) => (
          <ReviewItem key={review.id} review={review} />
        ))}
      </ul>
      {moreError && (
        <div className="mt-4">
          <Alert>{moreError}</Alert>
        </div>
      )}
      {hasMore && (
        <div className="mt-5 flex flex-col items-center gap-2">
          <Button variant="secondary" onClick={loadMore} loading={loadingMore}>
            Încarcă mai multe
          </Button>
          <p className="text-xs text-muted">
            {state.reviews.length} din {state.totalElements} recenzii
          </p>
        </div>
      )}
    </div>
  )
}
