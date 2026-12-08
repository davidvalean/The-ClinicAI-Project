import { formatRating } from '../utils/ratings'

// Doctor ratings. The backend sends averageRating = null while a doctor has fewer than 3 reviews
// (MIN_REVIEWS_FOR_RATING), and reviewCount always. The stars are decorative (aria-hidden):
// the rating is always written out as text too, so screen readers and colour-blind users get it.

const STAR_PATH =
  'M12 2.5l2.9 6.1 6.6.8-4.9 4.6 1.3 6.6L12 17.3l-5.9 3.3 1.3-6.6-4.9-4.6 6.6-.8z'

function StarIcon({ className = 'h-4 w-4', filled = true }) {
  return (
    <svg viewBox="0 0 24 24" className={className} aria-hidden="true">
      <path
        d={STAR_PATH}
        fill={filled ? 'currentColor' : 'none'}
        stroke="currentColor"
        strokeWidth={filled ? 0 : 1.6}
        strokeLinejoin="round"
      />
    </svg>
  )
}

function reviewsLabel(count) {
  return count === 1 ? '1 recenzie' : `${count} recenzii`
}

// Five stars, the first `value` (rounded) filled. Decorative only.
export function Stars({ value, className = 'h-4 w-4' }) {
  const filled = Math.round(value)
  return (
    <span className="inline-flex shrink-0 items-center text-amber-400" aria-hidden="true">
      {[1, 2, 3, 4, 5].map((star) => (
        <StarIcon key={star} className={className} filled={star <= filled} />
      ))}
    </span>
  )
}

// Compact rating: "★4.8 (12)". Without enough reviews: "Recenzii insuficiente (2)" or "Fără recenzii".
// size="lg" shows the five stars as well (used on the doctor's profile).
export default function RatingStars({ averageRating, reviewCount = 0, size = 'sm', className = '' }) {
  const large = size === 'lg'

  if (averageRating == null) {
    const text = reviewCount > 0 ? 'Recenzii insuficiente' : 'Fără recenzii'
    return (
      <span className={`inline-flex items-center gap-1.5 text-muted ${large ? 'text-sm' : 'text-xs'} ${className}`}>
        <StarIcon className={`${large ? 'h-5 w-5' : 'h-4 w-4'} text-black/20`} filled={false} />
        <span>
          {text}
          {reviewCount > 0 && <span aria-hidden="true"> ({reviewCount})</span>}
          {reviewCount > 0 && <span className="sr-only"> ({reviewsLabel(reviewCount)})</span>}
        </span>
      </span>
    )
  }

  const rating = formatRating(averageRating)
  return (
    <span className={`inline-flex items-center gap-1.5 ${large ? 'text-base' : 'text-sm'} ${className}`}>
      {large ? <Stars value={averageRating} className="h-5 w-5" /> : <StarIcon className="h-4 w-4 text-amber-400" />}
      <span aria-hidden="true">
        <span className="font-semibold text-ink">{rating}</span>
        <span className="text-muted"> ({reviewCount})</span>
      </span>
      <span className="sr-only">
        Nota medie {rating} din 5, din {reviewsLabel(reviewCount)}
      </span>
    </span>
  )
}
