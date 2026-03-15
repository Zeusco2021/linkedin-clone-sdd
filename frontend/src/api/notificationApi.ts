import http from './httpClient'

export interface Notification {
  id: number
  userId: number
  type: string
  actorId?: number
  entityId?: number
  entityType?: string
  message: string
  read: boolean
  createdAt: string
}

export const notificationApi = {
  getNotifications: (unreadOnly = false, page = 0) =>
    http.get('/notifications', { params: { unreadOnly, page, size: 20 } }).then(r => r.data),
  getUnreadCount: () =>
    http.get<{ count: number }>('/notifications/unread-count').then(r => r.data.count),
  markAsRead: (id: number) =>
    http.put(`/notifications/${id}/read`),
  markAllAsRead: () =>
    http.put('/notifications/read-all'),
  getPreferences: () =>
    http.get('/notifications/preferences').then(r => r.data),
  updatePreferences: (prefs: Record<string, boolean>) =>
    http.put('/notifications/preferences', prefs).then(r => r.data),
}
