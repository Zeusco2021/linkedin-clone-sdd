import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { useAppDispatch, useAppSelector } from '../../store/hooks'
import { register } from '../../store/slices/authSlice'
import LanguageSelector from '../../components/ui/LanguageSelector'
import LoadingSpinner from '../../components/ui/LoadingSpinner'

export default function RegisterPage() {
  const { t } = useTranslation()
  const dispatch = useAppDispatch()
  const { loading, error } = useAppSelector(s => s.auth)

  const [fullName, setFullName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [localError, setLocalError] = useState<string | null>(null)

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault()
    if (password !== confirmPassword) {
      setLocalError(t('auth.passwordMismatch'))
      return
    }
    if (password.length < 8) {
      setLocalError(t('auth.passwordTooShort'))
      return
    }
    setLocalError(null)
    dispatch(register({ email, password, fullName }))
  }

  const displayError = localError ?? error

  return (
    <div className="min-h-screen bg-linkedin-bg flex flex-col">
      <header className="flex justify-between items-center px-6 py-4">
        <svg viewBox="0 0 24 24" className="h-9 w-9 fill-linkedin-blue-light">
          <path d="M20.447 20.452h-3.554v-5.569c0-1.328-.027-3.037-1.852-3.037-1.853 0-2.136 1.445-2.136 2.939v5.667H9.351V9h3.414v1.561h.046c.477-.9 1.637-1.85 3.37-1.85 3.601 0 4.267 2.37 4.267 5.455v6.286zM5.337 7.433a2.062 2.062 0 01-2.063-2.065 2.064 2.064 0 112.063 2.065zm1.782 13.019H3.555V9h3.564v11.452zM22.225 0H1.771C.792 0 0 .774 0 1.729v20.542C0 23.227.792 24 1.771 24h20.451C23.2 24 24 23.227 24 22.271V1.729C24 .774 23.2 0 22.222 0h.003z"/>
        </svg>
        <LanguageSelector />
      </header>

      <main className="flex-1 flex items-start justify-center pt-8 px-4">
        <div className="w-full max-w-sm">
          <h1 className="text-2xl font-light text-linkedin-text mb-1">{t('auth.registerTitle')}</h1>
          <p className="text-sm text-linkedin-text-secondary mb-5">{t('auth.registerSubtitle')}</p>

          {displayError && (
            <div className="mb-4 p-3 bg-red-50 border border-red-200 rounded text-sm text-red-700">{displayError}</div>
          )}

          <form onSubmit={handleSubmit} className="bg-white rounded-lg shadow p-6 space-y-4">
            <div>
              <label className="block text-sm font-medium text-linkedin-text mb-1">{t('auth.fullName')}</label>
              <input
                type="text"
                required
                value={fullName}
                onChange={e => setFullName(e.target.value)}
                className="w-full border border-linkedin-border rounded px-3 py-2 text-sm focus:outline-none focus:border-linkedin-blue-light"
              />
            </div>
            <div>
              <label className="block text-sm font-medium text-linkedin-text mb-1">{t('auth.email')}</label>
              <input
                type="email"
                required
                value={email}
                onChange={e => setEmail(e.target.value)}
                className="w-full border border-linkedin-border rounded px-3 py-2 text-sm focus:outline-none focus:border-linkedin-blue-light"
              />
            </div>
            <div>
              <label className="block text-sm font-medium text-linkedin-text mb-1">{t('auth.password')}</label>
              <input
                type="password"
                required
                minLength={8}
                value={password}
                onChange={e => setPassword(e.target.value)}
                className="w-full border border-linkedin-border rounded px-3 py-2 text-sm focus:outline-none focus:border-linkedin-blue-light"
              />
            </div>
            <div>
              <label className="block text-sm font-medium text-linkedin-text mb-1">{t('auth.confirmPassword')}</label>
              <input
                type="password"
                required
                value={confirmPassword}
                onChange={e => setConfirmPassword(e.target.value)}
                className="w-full border border-linkedin-border rounded px-3 py-2 text-sm focus:outline-none focus:border-linkedin-blue-light"
              />
            </div>
            <p className="text-xs text-linkedin-text-secondary">{t('auth.termsNotice')}</p>
            <button
              type="submit"
              disabled={loading}
              className="w-full bg-linkedin-blue-light text-white rounded-full py-2 font-semibold text-sm hover:bg-linkedin-blue disabled:opacity-60 flex items-center justify-center gap-2"
            >
              {loading ? <LoadingSpinner size="sm" /> : t('auth.agree')}
            </button>
          </form>

          <p className="text-center text-sm text-linkedin-text-secondary mt-5">
            {t('auth.alreadyMember')}{' '}
            <Link to="/login" className="text-linkedin-blue-light font-semibold hover:underline">
              {t('auth.login')}
            </Link>
          </p>
        </div>
      </main>
    </div>
  )
}
