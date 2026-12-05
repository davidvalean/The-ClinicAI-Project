import { ButtonLink, EmptyState, PageHeader } from './ui'

// Temporary content for pages that are not built yet. Each page file in src/pages/ that still
// uses it will be replaced by its owner in its own branch, without touching App.jsx.
export default function ComingSoon({ title, description }) {
  return (
    <div>
      <PageHeader title={title} />
      <EmptyState icon="sparkle" title="Pagină în lucru" action={<ButtonLink to="/" variant="secondary">Înapoi la pagina principală</ButtonLink>}>
        {description}
      </EmptyState>
    </div>
  )
}
