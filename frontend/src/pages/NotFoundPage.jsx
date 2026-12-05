import { ButtonLink, EmptyState } from '../components/ui'

export default function NotFoundPage() {
  return (
    <EmptyState icon="alert" title="Page not found" action={<ButtonLink to="/">Back to the home page</ButtonLink>}>
      The link may be wrong or the page has been moved.
    </EmptyState>
  )
}
