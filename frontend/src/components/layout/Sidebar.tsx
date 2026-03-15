import { Link } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { useAppSelector } from '../../store/hooks'
import Avatar from '../ui/Avatar'

export default function Sidebar() {
  const { t } = useTranslation()
  const user = useAppSelector(s => s.auth.user)

  return (
    <aside className="w-56 flex-shrink-0 hidden lg:block">
      <div className="bg-white rounded-lg border border-linkedin-border overflow-hidden">
        {/* Banner + avatar */}
        <div className="h-14 bg-gradient-to-r from-linkedin-blue to-linkedin-blue-light" />
        <div className="px-4 pb-4 -mt-7">
          <Link to={`/profile/${user?.userId}`}>
            <Avatar src={undefined} name={user?.email} size="lg" className="border-2 border-white" />
          </Link>
          <Link
            to={`/profile/${user?.userId}`}
            className="block mt-2 text-sm font-semibold text-linkedin-text hover:underline truncate"
          >
            {user?.email?.split('@')[0]}
          </Link>
          <p className="text-xs text-linkedin-text-secondary mt-0.5">{t('sidebar.viewProfile')}</p>
        </div>
        <hr className="border-linkedin-border" />
        <div className="px-4 py-3 space-y-2">
          <Link to="/network" className="flex justify-between text-xs text-linkedin-text-secondary hover:text-linkedin-blue-light">
            <span>{t('sidebar.connections')}</span>
            <span className="font-semibold text-linkedin-text">—</span>
          </Link>
        </div>
        <hr className="border-linkedin-border" />
        <div className="px-4 py-3">
          <p className="text-xs font-semibold text-linkedin-text-secondary mb-2">{t('sidebar.recentItems')}</p>
          <Link to="/jobs" className="block text-xs text-linkedin-text hover:text-linkedin-blue-light py-0.5">
            # {t('nav.jobs')}
          </Link>
        </div>
      </div>
    </aside>
  )
}
