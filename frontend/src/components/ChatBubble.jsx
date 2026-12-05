import { useState } from 'react'
import { Link, useLocation } from 'react-router'
import Icon from './Icon'

// Floating "ask the assistant" button in the bottom-right corner of every page except the chat itself.
export default function ChatBubble() {
  const { pathname } = useLocation()
  const [hintVisible, setHintVisible] = useState(() => sessionStorage.getItem('clinicai.chatHint') !== 'hidden')

  if (pathname.startsWith('/asistent')) {
    return null
  }

  const hideHint = () => {
    sessionStorage.setItem('clinicai.chatHint', 'hidden')
    setHintVisible(false)
  }

  return (
    <div className="fixed right-4 bottom-4 z-30 flex items-end gap-3 sm:right-8 sm:bottom-8">
      {hintVisible && (
        <div className="relative hidden max-w-60 rounded-2xl bg-brand-600 px-5 py-3 text-sm text-white shadow-lg sm:block">
          <button type="button" onClick={hideHint} className="absolute top-1.5 right-2 text-white/70 hover:text-white" aria-label="Ascunde mesajul">
            <Icon name="close" className="h-4 w-4" />
          </button>
          <Link to="/asistent" className="block pr-3">
            Ai nevoie de ajutor? <br />
            <strong>Întreabă asistentul AI!</strong>
          </Link>
        </div>
      )}
      <Link
        to="/asistent"
        className="grid h-16 w-16 place-items-center rounded-full bg-brand-600 text-white shadow-xl ring-4 ring-white transition hover:scale-105 hover:bg-brand-700"
        aria-label="Deschide asistentul AI"
      >
        <Icon name="chat" className="h-8 w-8" />
      </Link>
    </div>
  )
}
