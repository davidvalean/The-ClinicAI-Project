import { useId, useState } from 'react'
import Icon from './Icon'

const INPUT_BASE =
  'w-full rounded-2xl border bg-white px-4 py-3 text-[15px] text-ink placeholder:text-black/35 transition focus:outline-none focus:ring-4'

function inputClass(error) {
  return `${INPUT_BASE} ${error ? 'border-brand-400 focus:border-brand-500 focus:ring-brand-100' : 'border-black/10 focus:border-brand-400 focus:ring-brand-50'}`
}

// A labelled input with its error message underneath. Extra props go to the <input>.
export default function FormField({ label, error, hint, type = 'text', ...inputProps }) {
  const id = useId()
  const [showPassword, setShowPassword] = useState(false)
  const isPassword = type === 'password'

  return (
    <div>
      <label htmlFor={id} className="mb-1.5 block text-sm font-medium text-ink">
        {label}
      </label>
      <div className="relative">
        <input
          id={id}
          type={isPassword && showPassword ? 'text' : type}
          className={`${inputClass(error)} ${isPassword ? 'pr-20' : ''}`}
          aria-invalid={Boolean(error)}
          aria-describedby={error || hint ? `${id}-help` : undefined}
          {...inputProps}
        />
        {isPassword && (
          <button
            type="button"
            onClick={() => setShowPassword((value) => !value)}
            className="absolute inset-y-0 right-3 my-auto h-8 rounded-full px-3 text-xs font-semibold text-muted hover:bg-black/5"
          >
            {showPassword ? 'Ascunde' : 'Arată'}
          </button>
        )}
      </div>
      {(error || hint) && (
        <p id={`${id}-help`} className={`mt-1.5 flex items-center gap-1 text-sm ${error ? 'text-brand-700' : 'text-muted'}`}>
          {error && <Icon name="alert" className="h-4 w-4 shrink-0" />}
          {error || hint}
        </p>
      )}
    </div>
  )
}
