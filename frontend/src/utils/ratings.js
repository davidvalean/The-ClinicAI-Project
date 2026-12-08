// "4.8": the backend already rounds averageRating to one decimal; this only keeps the ".0" (e.g. "5.0").
export function formatRating(value) {
  return Number(value).toFixed(1)
}
