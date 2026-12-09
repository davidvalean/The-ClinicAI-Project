import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router'
import { api, errorMessage } from '../api/client'
import DoctorAvatar from '../components/DoctorAvatar'
import Icon from '../components/Icon'
import { LogoMark } from '../components/Logo'
import RatingStars from '../components/RatingStars'
import { Alert, Button, Spinner } from '../components/ui'
import { useAuth } from '../context/auth'
import { dateParts, formatTime } from '../utils/dates'
import { specialtyLabel } from '../utils/specialties'

// Owner: Stefan (B). AI triage chat: GET /api/ai/history, POST /api/ai/chat and, for a recommended
// specialty, GET /api/recommendations/doctors (doctors with free slots in the next 7 days).
// Rules: the disclaimer is always visible; an urgent reply shows a red "call 112" banner and no booking buttons.

const MESSAGE_MAX = 1000

const SUGGESTIONS = [
  'I have had an itchy rash on my arm for a week',
  'My knee hurts when I climb stairs',
  'My child has had a fever for two days',
  'I often get headaches in the evening',
]

function chatErrorMessage(error) {
  if (error.response?.status === 429) {
    return error.response.data?.message ?? 'You have reached the daily message limit. Please try again tomorrow.'
  }
  if (error.response?.status === 503) {
    return error.response.data?.message ?? 'The AI assistant is not available right now. Please try again later.'
  }
  return errorMessage(error, 'Your message could not be sent. Please try again.')
}

function EmergencyBanner() {
  return (
    <div className="flex flex-col gap-3 rounded-2xl bg-brand-600 p-4 text-white shadow-md sm:flex-row sm:items-center" role="alert">
      <span className="grid h-11 w-11 shrink-0 place-items-center rounded-xl bg-white/15">
        <Icon name="alert" className="h-6 w-6" />
      </span>
      <div className="flex-1 text-sm">
        <p className="text-base font-semibold">Call 112 now</p>
        <p className="text-white/90">This may be a medical emergency. Do not wait for an appointment.</p>
      </div>
      <a href="tel:112" className="inline-flex shrink-0 items-center justify-center gap-2 rounded-full bg-white px-5 py-2.5 text-sm font-semibold text-brand-700 hover:bg-brand-50">
        <Icon name="phone" className="h-4 w-4" /> Call 112
      </a>
    </div>
  )
}

// Doctors of the recommended specialty with their first free slots, each linking to the booking page.
// They are shown in the order sent by the backend (best rated first), never re-sorted here.
// Urgent replies never get here (see AssistantBubble): only the 112 banner, no doctors, no ratings.
function RecommendedDoctors({ specialtyId, specialtyName }) {
  const [state, setState] = useState({ loading: true, doctors: [], error: '' })

  useEffect(() => {
    let cancelled = false
    api
      .get('/recommendations/doctors', { params: { specialtyId, limit: 3 } })
      .then(({ data }) => !cancelled && setState({ loading: false, doctors: data, error: '' }))
      .catch((error) => !cancelled && setState({ loading: false, doctors: [], error: errorMessage(error, 'Could not load the doctors.') }))
    return () => {
      cancelled = true
    }
  }, [specialtyId])

  const label = specialtyLabel(specialtyName)

  return (
    <div className="mt-3 rounded-2xl bg-white p-4 ring-1 ring-black/5">
      <p className="mb-3 text-sm font-semibold">
        {label} doctors with free times in the next 7 days
      </p>
      {state.loading ? (
        <div className="flex justify-center py-4">
          <Spinner className="h-6 w-6 border-2" />
        </div>
      ) : state.error ? (
        <p className="text-sm text-muted">{state.error}</p>
      ) : state.doctors.length === 0 ? (
        <p className="text-sm text-muted">
          No free times in the next 7 days.{' '}
          <Link to={`/medici?specialitate=${specialtyId}`} className="font-semibold text-brand-600 hover:text-brand-700">
            See all {label} doctors
          </Link>
        </p>
      ) : (
        <ul className="space-y-3">
          {state.doctors.map(({ doctor, freeSlots }) => {
            const name = `Dr. ${doctor.firstName} ${doctor.lastName}`
            return (
              <li key={doctor.id} className="flex flex-col gap-3 rounded-xl bg-canvas p-3 sm:flex-row sm:items-center">
                <Link to={`/medici/${doctor.id}`} className="flex min-w-0 flex-1 items-center gap-3">
                  <DoctorAvatar seed={doctor.id} gender={doctor.gender} age={doctor.age} firstName={doctor.firstName} className="h-11 w-11" title={name} />
                  <span className="min-w-0">
                    <span className="block truncate font-semibold hover:text-brand-600">{name}</span>
                    <span className="block text-xs text-muted">{label}</span>
                    <RatingStars averageRating={doctor.averageRating} reviewCount={doctor.reviewCount} className="mt-0.5" />
                  </span>
                </Link>
                <div className="flex flex-wrap gap-1.5">
                  {freeSlots.map((slot) => {
                    const { weekday, day, month } = dateParts(slot.startTime)
                    return (
                      <Link
                        key={slot.startTime}
                        to={`/medici/${doctor.id}/programare`}
                        className="rounded-full bg-white px-3 py-1.5 text-xs font-semibold ring-1 ring-black/10 hover:bg-brand-50 hover:ring-brand-300"
                        title={`Book with ${name}`}
                      >
                        {weekday} {day} {month}, {formatTime(slot.startTime)}
                      </Link>
                    )
                  })}
                </div>
              </li>
            )
          })}
        </ul>
      )}
    </div>
  )
}

function UserBubble({ message }) {
  return (
    <li className="flex justify-end">
      <div className={`max-w-[85%] rounded-3xl rounded-br-md bg-brand-600 px-4 py-3 whitespace-pre-line text-white sm:max-w-[70%] ${message.pending ? 'opacity-70' : ''}`}>
        {message.content}
      </div>
    </li>
  )
}

function AssistantBubble({ message, showDoctors }) {
  const hasRecommendation = message.recommendedSpecialtyId && !message.urgent
  return (
    <li className="flex items-start gap-3">
      <LogoMark className="mt-1 h-8 w-8 shrink-0" />
      <div className="max-w-[90%] min-w-0 sm:max-w-[75%]">
        {message.urgent && (
          <div className="mb-2">
            <EmergencyBanner />
          </div>
        )}
        <div
          className={`rounded-3xl rounded-tl-md px-4 py-3 whitespace-pre-line ${
            message.urgent ? 'bg-brand-50 text-brand-900 ring-1 ring-brand-200' : 'bg-canvas text-ink'
          }`}
        >
          {message.content}
        </div>
        {hasRecommendation &&
          (showDoctors ? (
            <RecommendedDoctors specialtyId={message.recommendedSpecialtyId} specialtyName={message.recommendedSpecialtyName} />
          ) : (
            <Link
              to={`/medici?specialitate=${message.recommendedSpecialtyId}`}
              className="mt-2 inline-flex items-center gap-1 text-sm font-semibold text-brand-600 hover:text-brand-700"
            >
              Recommended: {specialtyLabel(message.recommendedSpecialtyName)} <Icon name="arrow" className="h-4 w-4" />
            </Link>
          ))}
      </div>
    </li>
  )
}

export default function AiChatPage() {
  const { user } = useAuth()
  const [messages, setMessages] = useState(null)
  const [loadError, setLoadError] = useState('')
  const [text, setText] = useState('')
  const [sending, setSending] = useState(false)
  const [sendError, setSendError] = useState('')
  const listEnd = useRef(null)
  const input = useRef(null)

  useEffect(() => {
    let cancelled = false
    api
      .get('/ai/history')
      .then(({ data }) => !cancelled && setMessages(data))
      .catch((error) => {
        if (!cancelled) {
          setLoadError(errorMessage(error, 'Could not load your conversation.'))
          setMessages([])
        }
      })
    return () => {
      cancelled = true
    }
  }, [])

  // Keep the newest message in view.
  useEffect(() => {
    listEnd.current?.scrollIntoView({ behavior: 'smooth', block: 'end' })
  }, [messages, sending])

  async function send(content) {
    const message = content.trim()
    if (!message || sending) return
    const pendingId = `pending-${Date.now()}`
    setSendError('')
    setText('')
    setSending(true)
    setMessages((current) => [...(current ?? []), { id: pendingId, role: 'USER', content: message, pending: true }])
    try {
      const { data } = await api.post('/ai/chat', { message })
      setMessages((current) =>
        current.map((item) => (item.id === pendingId ? { ...item, pending: false } : item)).concat(data),
      )
    } catch (error) {
      // Nothing was saved by the backend: take the message out of the list and give it back to the patient.
      setMessages((current) => current.filter((item) => item.id !== pendingId))
      setText(message)
      setSendError(chatErrorMessage(error))
    } finally {
      setSending(false)
      input.current?.focus()
    }
  }

  function handleKeyDown(event) {
    // Enter sends, Shift+Enter adds a new line.
    if (event.key === 'Enter' && !event.shiftKey) {
      event.preventDefault()
      send(text)
    }
  }

  // Only the latest recommendation shows the doctors with free slots; older ones show a link.
  const lastRecommendationId = [...(messages ?? [])]
    .reverse()
    .find((message) => message.role === 'ASSISTANT' && message.recommendedSpecialtyId && !message.urgent)?.id

  return (
    <div className="pb-6">
      <div className="mb-6 flex flex-col gap-2 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <p className="mb-2 text-sm font-semibold tracking-wider text-brand-600 uppercase">AI assistant</p>
          <h1 className="font-display text-3xl sm:text-4xl">Which specialist do you need?</h1>
        </div>
        <Link to="/medici" className="flex items-center gap-1 text-sm font-semibold text-muted hover:text-brand-600">
          Browse doctors instead <Icon name="arrow" className="h-4 w-4" />
        </Link>
      </div>

      <div className="flex h-[calc(100dvh-12rem)] min-h-[32rem] flex-col overflow-hidden rounded-[2rem] bg-white shadow-sm ring-1 ring-black/5">
        {/* disclaimer, always visible */}
        <div className="flex items-start gap-3 border-b border-black/5 bg-sky-50/60 px-5 py-3 text-sm text-sky-900 sm:px-8">
          <Icon name="shield" className="mt-0.5 h-5 w-5 shrink-0" />
          <p>
            The assistant only suggests a specialty. It does <strong>not</strong> diagnose and does not replace a doctor. In an emergency, call{' '}
            <a href="tel:112" className="font-semibold underline">
              112
            </a>
            .
          </p>
        </div>

        <div className="flex-1 overflow-y-auto px-4 py-6 sm:px-8">
          {messages === null ? (
            <div className="flex h-full items-center justify-center">
              <Spinner />
            </div>
          ) : (
            <ul className="space-y-5">
              {loadError && <Alert>{loadError}</Alert>}
              {/* greeting, shown above the conversation */}
              <li className="flex items-start gap-3">
                <LogoMark className="mt-1 h-8 w-8 shrink-0" />
                <div className="max-w-[90%] rounded-3xl rounded-tl-md bg-canvas px-4 py-3 sm:max-w-[75%]">
                  <p>
                    Hi{user?.firstName ? `, ${user.firstName}` : ''}! Tell me what you feel, since when and how strong it is, and I will suggest the
                    right specialty.
                  </p>
                </div>
              </li>
              {messages.length === 0 && !loadError && (
                <li className="flex flex-wrap gap-2 pl-11">
                  {SUGGESTIONS.map((suggestion) => (
                    <button
                      key={suggestion}
                      type="button"
                      onClick={() => send(suggestion)}
                      className="rounded-full bg-white px-4 py-2 text-left text-sm ring-1 ring-black/10 hover:bg-brand-50 hover:ring-brand-300"
                    >
                      {suggestion}
                    </button>
                  ))}
                </li>
              )}
              {messages.map((message) =>
                message.role === 'USER' ? (
                  <UserBubble key={message.id} message={message} />
                ) : (
                  <AssistantBubble key={message.id} message={message} showDoctors={message.id === lastRecommendationId} />
                ),
              )}
              {sending && (
                <li className="flex items-center gap-3" aria-live="polite">
                  <LogoMark className="h-8 w-8 shrink-0" />
                  <span className="flex gap-1 rounded-3xl bg-canvas px-4 py-4" aria-label="The assistant is typing">
                    {[0, 150, 300].map((delay) => (
                      <span key={delay} className="h-2 w-2 animate-bounce rounded-full bg-muted/60" style={{ animationDelay: `${delay}ms` }} />
                    ))}
                  </span>
                </li>
              )}
              <li ref={listEnd} aria-hidden="true" />
            </ul>
          )}
        </div>

        <form
          onSubmit={(event) => {
            event.preventDefault()
            send(text)
          }}
          className="border-t border-black/5 p-3 sm:p-5"
        >
          {sendError && (
            <div className="mb-3">
              <Alert>{sendError}</Alert>
            </div>
          )}
          <div className="flex items-end gap-2">
            <label htmlFor="chat-message" className="sr-only">
              Your message
            </label>
            <textarea
              id="chat-message"
              ref={input}
              rows={1}
              maxLength={MESSAGE_MAX}
              value={text}
              onChange={(event) => setText(event.target.value)}
              onKeyDown={handleKeyDown}
              placeholder="Describe your symptoms..."
              disabled={messages === null}
              className="max-h-40 min-h-12 flex-1 resize-none rounded-3xl bg-canvas px-5 py-3 text-ink ring-1 ring-black/10 outline-none [field-sizing:content] placeholder:text-muted/70 focus:bg-white focus:ring-2 focus:ring-brand-500"
            />
            <Button type="submit" className="h-12 w-12 shrink-0 !px-0" loading={sending} disabled={!text.trim()} aria-label="Send">
              {!sending && <Icon name="arrow" className="h-5 w-5" />}
            </Button>
          </div>
          <p className="mt-1.5 px-2 text-right text-xs text-muted">
            Enter to send, Shift+Enter for a new line · {text.length}/{MESSAGE_MAX}
          </p>
        </form>
      </div>
    </div>
  )
}
