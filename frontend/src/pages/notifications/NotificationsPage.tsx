import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useAppDispatch } from '../../store/hooks'
import { setUnreadNotifications } from '../../store/slices/uiSlice'
import { notificationApi, type Notification } from '../../api/notificationApi'
import { useWebSocket } from '../../hooks/useWebSocket'
import LoadingSpinner from '../../components/ui/LoadingSpinner'

const TYPE_ICONS: Record<string, string> = {
  CONNECTION_REQUEST:  '🤝',
  CONNECTION_ACCEPTED: '✅',
  POST_REACTION:       '👍',
  POST_COMMENT:        '💬',
  MESSAGE_RECEIVED:    '✉️',
  JOB_APPLICATION:     '💼',
}

export default function NotificationsPage() {
  const { t } = useTranslation()
  const dispatch = useAppDispatch()
  const [notifications, setNotifications] = useState<Notification[]>([])
  const [loading, setLoading] = useState(true)
  const [unreadOnly, setUnreadOnly] = useState(false)

  const load = async (unread = false) => {
    setLoading(true)
    try {
      const data = await notificationApi.getNotifications(unread)
      setNotifications(data.content ?? data)
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => { load(unreadOnly) }, [unreadOnly]) // eslint-disable-line react-hooks/exhaustive-deps

  // Real-time via WebSocket
  useWebSocket('/ws/notifications', (data) => {
    const notif = data as Notification
    setNotifications(prev => [notif, ...prev])
    dispatch(setUnreadNotifications(notifications.filter(n => !n.read).length + 1))
  })

  const handleMarkRead = async (id: number) => {
    await notificationApi.markAsRead(id)
    setNotifications(prev => prev.map(n => n.id === id ? { ...n, read: true } : n))
    const unread = notifications.filter(n => !n.read && n.id !== id).length
    dispatch(setUnreadNotifications(unread))
  }

  const handleMarkAllRead = async () => {
    await notificationApi.markAllAsRead()
    setNotifications(prev => prev.map(n => ({ ...n, read: true })))
    dispatch(setUnreadNotifications(0))
  }

  return (
    <div className="max-w-2xl mx-auto px-4 py-6">
      <div className="bg-white rounded-lg border border-linkedin-border overflow-hidden">
        <div className="flex items-center justify-between px-5 py-4 border-b border-linkedin-border">
          <h1 className="font-semibold text-linkedin-text">{t('notifications.title')}</h1>
          <div className="flex items-center gap-3">
            <label className="flex items-center gap-1.5 text-xs text-linkedin-text-secondary cursor-pointer">
              <input
                type="checkbox"
                checked={unreadOnly}
                onChange={e => setUnreadOnly(e.target.checked)}
                className="rounded"
              />
              {t('notifications.unreadOnly')}
            </label>
            <button
              onClick={handleMarkAllRead}
              className="text-xs text-linkedin-blue-light hover:underline font-semibold"
            >
              {t('notifications.markAllRead')}
            </button>
          </div>
        </div>

        {loading ? (
          <div className="flex justify-center py-12"><LoadingSpinner /></div>
        ) : notifications.length === 0 ? (
          <div className="text-center py-12 text-sm text-linkedin-text-secondary">
            {t('notifications.empty')}
          </div>
        ) : (
          <ul>
            {notifications.map(n => (
              <li
                key={n.id}
                onClick={() => !n.read && handleMarkRead(n.id)}
                className={`flex items-start gap-4 px-5 py-4 border-b border-linkedin-border last:border-0 cursor-pointer hover:bg-gray-50 transition-colors
                  ${!n.read ? 'bg-blue-50' : ''}`}
              >
                <span className="text-2xl flex-shrink-0 mt-0.5">
                  {TYPE_ICONS[n.type] ?? '🔔'}
                </span>
                <div className="flex-1 min-w-0">
                  <p className="text-sm text-linkedin-text">{n.message}</p>
                  <p className="text-xs text-linkedin-text-secondary mt-0.5">
                    {new Date(n.createdAt).toLocaleString()}
                  </p>
                </div>
                {!n.read && (
                  <div className="w-2 h-2 bg-linkedin-blue-light rounded-full flex-shrink-0 mt-2" />
                )}
              </li>
            ))}
          </ul>
        )}
      </div>
    </div>
  )
}
