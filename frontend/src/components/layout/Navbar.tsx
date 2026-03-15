import { Link, useNavigate, useLocation } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { useState } from 'react'
import { useAppDispatch, useAppSelector } from '../../store/hooks'
import { logout } from '../../store/slices/authSlice'
import { useNotificationCount } from '../../hooks/useNotificationCount'
import Avatar from '../ui/Avatar'
import LanguageSelector from '../ui/LanguageSelector'

const NAV_ITEMS = [
  { key: 'home',          path: '/',             icon: HomeIcon },
  { key: 'network',       path: '/network',      icon: PeopleIcon },
  { key: 'jobs',          path: '/jobs',         icon: BriefcaseIcon },
  { key: 'messaging',     path: '/messaging',    icon: ChatIcon },
  { key: 'notifications', path: '/notifications',icon: BellIcon },
]

export default function Navbar() {
  const { t }       = useTranslation()
  const dispatch    = useAppDispatch()
  const navigate    = useNavigate()
  const location    = useLocation()
  const user        = useAppSelector(s => s.auth.user)
  const unread      = useAppSelector(s => s.ui.unreadNotifications)
  const [search, setSearch] = useState('')
  const [menuOpen, setMenuOpen] = useState(false)

  // Initialize unread count from backend on mount
  useNotificationCount()

  const handleLogout = () => {
    dispatch(logout())
    navigate('/login')
  }

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault()
    if (search.trim()) navigate(`/search?q=${encodeURIComponent(search.trim())}`)
  }

  return (
    <header className="fixed top-0 left-0 right-0 z-40 bg-white border-b border-linkedin-border shadow-sm">
      <div className="max-w-6xl mx-auto px-4 h-14 flex items-center gap-2">
        {/* Logo */}
        <Link to="/" className="flex-shrink-0 mr-1">
          <svg viewBox="0 0 24 24" className="h-8 w-8 fill-linkedin-blue-light" aria-label="LinkedIn Clone">
            <path d="M20.447 20.452h-3.554v-5.569c0-1.328-.027-3.037-1.852-3.037-1.853 0-2.136 1.445-2.136 2.939v5.667H9.351V9h3.414v1.561h.046c.477-.9 1.637-1.85 3.37-1.85 3.601 0 4.267 2.37 4.267 5.455v6.286zM5.337 7.433a2.062 2.062 0 01-2.063-2.065 2.064 2.064 0 112.063 2.065zm1.782 13.019H3.555V9h3.564v11.452zM22.225 0H1.771C.792 0 0 .774 0 1.729v20.542C0 23.227.792 24 1.771 24h20.451C23.2 24 24 23.227 24 22.271V1.729C24 .774 23.2 0 22.222 0h.003z"/>
          </svg>
        </Link>

        {/* Búsqueda */}
        <form onSubmit={handleSearch} className="flex-1 max-w-xs">
          <input
            type="search"
            value={search}
            onChange={e => setSearch(e.target.value)}
            placeholder={t('nav.search')}
            className="w-full bg-gray-100 rounded px-3 py-1.5 text-sm focus:outline-none focus:ring-1 focus:ring-linkedin-blue-light"
          />
        </form>

        {/* Navegación */}
        <nav className="hidden md:flex items-center gap-1 ml-2">
          {NAV_ITEMS.map(({ key, path, icon: Icon }) => {
            const active = location.pathname === path
            return (
              <Link
                key={key}
                to={path}
                className={`flex flex-col items-center px-3 py-1 text-xs rounded transition-colors relative
                  ${active ? 'text-linkedin-text border-b-2 border-linkedin-text' : 'text-linkedin-text-secondary hover:text-linkedin-text'}`}
              >
                <div className="relative">
                  <Icon className="h-5 w-5" />
                  {key === 'notifications' && unread > 0 && (
                    <span className="absolute -top-1 -right-1 bg-red-500 text-white text-xs rounded-full h-4 w-4 flex items-center justify-center font-bold">
                      {unread > 9 ? '9+' : unread}
                    </span>
                  )}
                </div>
                <span className="mt-0.5">{t(`nav.${key}`)}</span>
              </Link>
            )
          })}
        </nav>

        {/* Selector de idioma + Avatar */}
        <div className="flex items-center gap-2 ml-auto">
          <LanguageSelector />
          <div className="relative">
            <button
              onClick={() => setMenuOpen(v => !v)}
              className="flex flex-col items-center text-xs text-linkedin-text-secondary hover:text-linkedin-text"
            >
              <Avatar src={undefined} name={user?.email} size="sm" />
              <span className="mt-0.5 hidden md:block">Yo ▾</span>
            </button>
            {menuOpen && (
              <div className="absolute right-0 top-full mt-1 w-48 bg-white rounded-lg shadow-lg border border-linkedin-border py-1 z-50">
                <Link
                  to={`/profile/${user?.userId}`}
                  className="block px-4 py-2 text-sm hover:bg-gray-50"
                  onClick={() => setMenuOpen(false)}
                >
                  Ver perfil
                </Link>
                <hr className="my-1" />
                <button
                  onClick={handleLogout}
                  className="w-full text-left px-4 py-2 text-sm hover:bg-gray-50 text-red-600"
                >
                  {t('auth.logout')}
                </button>
              </div>
            )}
          </div>
        </div>
      </div>
    </header>
  )
}

// ── Iconos inline ─────────────────────────────────────────────────────────────
function HomeIcon({ className }: { className?: string }) {
  return <svg className={className} fill="currentColor" viewBox="0 0 24 24"><path d="M23 9.01L12 .5.999 9.01V23h8v-7h6v7h8V9.01z"/></svg>
}
function PeopleIcon({ className }: { className?: string }) {
  return <svg className={className} fill="currentColor" viewBox="0 0 24 24"><path d="M12 12c2.7 0 4.8-2.1 4.8-4.8S14.7 2.4 12 2.4 7.2 4.5 7.2 7.2 9.3 12 12 12zm0 2.4c-3.2 0-9.6 1.6-9.6 4.8v2.4h19.2v-2.4c0-3.2-6.4-4.8-9.6-4.8z"/></svg>
}
function BriefcaseIcon({ className }: { className?: string }) {
  return <svg className={className} fill="currentColor" viewBox="0 0 24 24"><path d="M20 7h-4V5c0-1.1-.9-2-2-2h-4c-1.1 0-2 .9-2 2v2H4c-1.1 0-2 .9-2 2v11c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V9c0-1.1-.9-2-2-2zm-8-2h4v2h-4V5z"/></svg>
}
function ChatIcon({ className }: { className?: string }) {
  return <svg className={className} fill="currentColor" viewBox="0 0 24 24"><path d="M20 2H4c-1.1 0-2 .9-2 2v18l4-4h14c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2z"/></svg>
}
function BellIcon({ className }: { className?: string }) {
  return <svg className={className} fill="currentColor" viewBox="0 0 24 24"><path d="M12 22c1.1 0 2-.9 2-2h-4c0 1.1.9 2 2 2zm6-6V11c0-3.07-1.64-5.64-4.5-6.32V4c0-.83-.67-1.5-1.5-1.5s-1.5.67-1.5 1.5v.68C7.63 5.36 6 7.92 6 11v5l-2 2v1h16v-1l-2-2z"/></svg>
}
