import { useEffect, useState } from 'react'
import { api, errorMessage } from '../api/client'
import { dateParts, formatTime } from '../utils/dates'
import Icon from './Icon'
import { LogoMark } from './Logo'
import { Alert, Button, EmptyState, LoadingBlock, Modal } from './ui'

// Owner: Stefan (B). What the doctor of an appointment can see about the patient's AI chat:
// - GET  /api/appointments/{id}/ai-chat     the conversation, read only (no input, no actions)
// - POST /api/appointments/{id}/ai-summary  an AI summary of it (severity, symptoms, short text)
// The backend refuses both for other doctors and for cancelled appointments.

const SEVERITY = {
  URGENT: { label: 'Urgent', style: 'bg-brand-600 text-white ring-brand-600' },
  HIGH: { label: 'High', style: 'bg-brand-50 text-brand-700 ring-brand-200' },
  MEDIUM: { label: 'Medium', style: 'bg-orange-50 text-orange-700 ring-orange-200' },
  LOW: { label: 'Low', style: 'bg-emerald-50 text-emerald-700 ring-emerald-200' },
}

function patientName(appointment) {
  return `${appointment.patientFirstName} ${appointment.patientLastName}`
}

function messageTime(value) {
  const { day, month } = dateParts(value)
  return `${day} ${month}, ${formatTime(value)}`
}

// Same look as the bubbles of the patient's chat page, without any button or link.
function ReadOnlyBubble({ message }) {
  if (message.role === 'USER') {
    return (
      <li className="flex flex-col items-end">
        <span className="mb-1 px-2 text-xs text-muted">Patient · {messageTime(message.createdAt)}</span>
        <div className="max-w-[85%] rounded-3xl rounded-br-md bg-brand-600 px-4 py-3 whitespace-pre-line text-white sm:max-w-[75%]">
          {message.content}
        </div>
      </li>
    )
  }

  return (
    <li className="flex items-start gap-3">
      <LogoMark className="mt-6 h-8 w-8 shrink-0" />
      <div className="max-w-[85%] min-w-0 sm:max-w-[75%]">
        <span className="mb-1 block px-2 text-xs text-muted">AI assistant · {messageTime(message.createdAt)}</span>
        {message.urgent && (
          <p className="mb-2 inline-flex items-center gap-1.5 rounded-full bg-brand-600 px-3 py-1 text-xs font-semibold text-white">
            <Icon name="alert" className="h-3.5 w-3.5" /> Urgent: the patient was told to call 112
          </p>
        )}
        <div
          className={`rounded-3xl rounded-tl-md px-4 py-3 whitespace-pre-line ${
            message.urgent ? 'bg-brand-50 text-brand-900 ring-2 ring-brand-300' : 'bg-canvas text-ink'
          }`}
        >
          {message.content}
        </div>
        {message.recommendedSpecialtyName && !message.urgent && (
          <p className="mt-1.5 px-2 text-xs font-semibold text-muted">Recommended specialty: {message.recommendedSpecialtyName}</p>
        )}
      </div>
    </li>
  )
}

export function AiConversationModal({ appointment, onClose }) {
  // Stored together with the appointment id, so an answer for another appointment is never shown.
  const [state, setState] = useState({ id: null, messages: [], error: '' })

  useEffect(() => {
    let cancelled = false
    api
      .get(`/appointments/${appointment.id}/ai-chat`)
      .then(({ data }) => !cancelled && setState({ id: appointment.id, messages: data, error: '' }))
      .catch(
        (error) =>
          !cancelled &&
          setState({ id: appointment.id, messages: [], error: errorMessage(error, "Could not load the patient's conversation.") }),
      )
    return () => {
      cancelled = true
    }
  }, [appointment.id])

  const loading = state.id !== appointment.id
  const urgentCount = state.messages.filter((message) => message.urgent).length

  return (
    <Modal title="AI conversation" subtitle={`${patientName(appointment)} · read only`} onClose={onClose}>
      {loading ? (
        <LoadingBlock text="Loading the conversation..." />
      ) : state.error ? (
        <Alert>{state.error}</Alert>
      ) : state.messages.length === 0 ? (
        <EmptyState icon="chat" title="The patient has not talked to the AI assistant">
          There is no conversation to show for this patient.
        </EmptyState>
      ) : (
        <>
          <p className="mb-4 text-sm text-muted">
            {state.messages.length} messages, oldest first.
            {urgentCount > 0 && (
              <span className="ml-1 font-semibold text-brand-700">
                {urgentCount} urgent {urgentCount === 1 ? 'reply' : 'replies'}.
              </span>
            )}
          </p>
          <ul className="space-y-5">
            {state.messages.map((message) => (
              <ReadOnlyBubble key={message.id} message={message} />
            ))}
          </ul>
        </>
      )}
    </Modal>
  )
}

// The summary is kept by the appointment card (summary / onSummary), so reopening the dialog does not
// call the model again; "Regenerate" asks for a new one.
export function AiSummaryModal({ appointment, summary, onSummary, onClose }) {
  const [loading, setLoading] = useState(!summary)
  const [error, setError] = useState('')

  useEffect(() => {
    if (summary) return undefined
    let cancelled = false
    api
      .post(`/appointments/${appointment.id}/ai-summary`)
      .then(({ data }) => !cancelled && onSummary(data))
      .catch((requestError) => !cancelled && setError(errorMessage(requestError, 'Could not generate the summary.')))
      .finally(() => !cancelled && setLoading(false))
    return () => {
      cancelled = true
    }
    // Only on open: a later summary comes from "Regenerate".
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [appointment.id])

  async function regenerate() {
    setLoading(true)
    setError('')
    try {
      const { data } = await api.post(`/appointments/${appointment.id}/ai-summary`)
      onSummary(data)
    } catch (requestError) {
      setError(errorMessage(requestError, 'Could not generate the summary.'))
    } finally {
      setLoading(false)
    }
  }

  const severity = summary?.severity ? SEVERITY[summary.severity] : null
  const empty = summary && summary.messageCount === 0

  return (
    <Modal
      title="AI summary"
      subtitle={patientName(appointment)}
      onClose={onClose}
      footer={
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          {/* disclaimer, always visible */}
          <p className="flex items-start gap-2 text-sm text-sky-900">
            <Icon name="shield" className="mt-0.5 h-4 w-4 shrink-0" />
            Automatically generated summary, not a diagnosis.
          </p>
          {!empty && (
            <Button variant="secondary" className="shrink-0" onClick={regenerate} loading={loading} disabled={loading}>
              <Icon name="sparkle" className="h-4 w-4" /> Regenerate
            </Button>
          )}
        </div>
      }
    >
      {error && (
        <div className="mb-4">
          <Alert>{error}</Alert>
        </div>
      )}
      {loading && !summary ? (
        <LoadingBlock text="Generating the summary..." />
      ) : !summary ? (
        !error && <LoadingBlock />
      ) : empty ? (
        <EmptyState icon="chat" title={summary.summary}>
          There is nothing to summarise for this patient.
        </EmptyState>
      ) : (
        <div className={`space-y-5 transition ${loading ? 'opacity-50' : ''}`} aria-busy={loading}>
          <div className="flex flex-wrap items-center gap-3">
            <span className="text-sm font-semibold">Severity</span>
            <span className={`inline-flex items-center gap-1.5 rounded-full px-3 py-1 text-sm font-semibold ring-1 ${severity?.style ?? 'bg-canvas text-ink ring-black/10'}`}>
              {(summary.severity === 'URGENT' || summary.severity === 'HIGH') && <Icon name="alert" className="h-4 w-4" />}
              {severity?.label ?? summary.severity}
            </span>
          </div>

          {summary.severity === 'URGENT' && (
            <Alert>The AI assistant told this patient to call 112 or described signs of an emergency.</Alert>
          )}

          <div>
            <h3 className="mb-2 text-sm font-semibold">Symptoms described by the patient</h3>
            {summary.symptoms.length === 0 ? (
              <p className="text-sm text-muted">No specific symptoms were described.</p>
            ) : (
              <ul className="space-y-2">
                {summary.symptoms.map((symptom, index) => (
                  <li key={index} className="flex items-start gap-2 rounded-xl bg-canvas px-3 py-2 text-sm">
                    <span className="mt-1.5 h-1.5 w-1.5 shrink-0 rounded-full bg-brand-600" />
                    {symptom}
                  </li>
                ))}
              </ul>
            )}
          </div>

          <div>
            <h3 className="mb-2 text-sm font-semibold">Summary</h3>
            <p className="text-sm whitespace-pre-line">{summary.summary}</p>
          </div>

          <p className="text-xs text-muted">
            Based on {summary.messageCount} messages · generated at {formatTime(summary.generatedAt)}
          </p>
        </div>
      )}
    </Modal>
  )
}
