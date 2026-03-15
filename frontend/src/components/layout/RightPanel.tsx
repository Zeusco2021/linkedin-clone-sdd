import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { useAppSelector } from '../../store/hooks'
import { userApi, type UserProfile } from '../../api/userApi'
import Avatar from '../ui/Avatar'

export default function RightPanel() {
  const { t } = useTranslation()
  const user = useAppSelector((s: { auth: { user: { userId: string } | null } }) => s.auth.user)
  const [suggestions, setSuggestions] = useState<UserProfile[]>([])

  useEffect(() => {
    if (!user) return
    userApi.getSuggestions(Number(user.userId))
      .then((data: UserProfile[]) => setSuggestions(data.slice(0, 3)))
      .catch(() => {})
  }, [user])

  return (
    <aside className="w-72 flex-shrink-0 hidden xl:block space-y-3">
      {suggestions.length > 0 && (
        <div className="bg-white rounded-lg border border-linkedin-border p-4">
          <h3 className="text-sm font-semibold text-linkedin-text mb-3">{t('rightPanel.peopleYouMayKnow')}</h3>
          <ul className="space-y-3">
            {suggestions.map((s: UserProfile) => (
              <li key={s.userId} className="flex items-center gap-3">
                <Avatar src={undefined} name={s.fullName} size="sm" />
                <div className="flex-1 min-w-0">
                  <Link to={`/profile/${s.userId}`} className="text-xs font-semibold text-linkedin-text hover:underline truncate block">
                    {s.fullName}
                  </Link>
                  {s.headline && <p className="text-xs text-linkedin-text-secondary truncate">{s.headline}</p>}
                </div>
                <button className="text-xs border border-linkedin-blue-light text-linkedin-blue-light rounded-full px-3 py-1 hover:bg-blue-50 flex-shrink-0">
                  {t('profile.connect')}
                </button>
              </li>
            ))}
          </ul>
        </div>
      )}

      <div className="bg-white rounded-lg border border-linkedin-border p-4">
        <h3 className="text-sm font-semibold text-linkedin-text mb-2">{t('rightPanel.linkedinNews')}</h3>
        <ul className="space-y-2 text-xs text-linkedin-text-secondary">
          <li className="hover:text-linkedin-text cursor-pointer">• {t('rightPanel.newsPlaceholder1')}</li>
          <li className="hover:text-linkedin-text cursor-pointer">• {t('rightPanel.newsPlaceholder2')}</li>
          <li className="hover:text-linkedin-text cursor-pointer">• {t('rightPanel.newsPlaceholder3')}</li>
        </ul>
      </div>
    </aside>
  )
}
