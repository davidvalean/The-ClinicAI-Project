import { useEffect } from 'react'
import { Outlet, useLocation } from 'react-router'
import ChatBubble from './ChatBubble'
import Footer from './Footer'
import Navbar from './Navbar'

// Frame of every page: header, the page itself (<Outlet />), footer and the floating chat button.
export default function Layout() {
  const { pathname } = useLocation()

  // Start each new page at the top.
  useEffect(() => {
    window.scrollTo(0, 0)
  }, [pathname])

  return (
    <div className="flex min-h-screen flex-col">
      <Navbar />
      <main className="mx-auto w-full max-w-7xl flex-1 px-3 pt-8 sm:px-6 sm:pt-10">
        <Outlet />
      </main>
      <Footer />
      <ChatBubble />
    </div>
  )
}
