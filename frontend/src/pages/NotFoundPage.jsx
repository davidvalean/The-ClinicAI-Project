import { ButtonLink, EmptyState } from '../components/ui'

export default function NotFoundPage() {
  return (
    <EmptyState icon="alert" title="Pagina nu există" action={<ButtonLink to="/">Înapoi la pagina principală</ButtonLink>}>
      Linkul poate fi greșit sau pagina a fost mutată.
    </EmptyState>
  )
}
