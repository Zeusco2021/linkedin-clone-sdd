import { useEffect } from 'react'
import { useAppDispatch, useAppSelector } from '../store/hooks'
import { setUnreadNotifications } from '../store/slices/uiSlice'
import { notificationApi } from '../api/notificationApi'

/**
 * Fetches the unread notification count on mount and stores it in Redux.
 * Should be called once in a top-level authenticated component (e.g. Navbar).
 */
export function useNotificationCount() {
  const dispatch = useAppDispatch()
  const isAuthenticated = useAppSelector(s => s.auth.isAuthenticated)

  useEffect(() => {
    if (!isAuthenticated) return
    notificationApi.getUnreadCount()
      .then(count => dispatch(setUnreadNotifications(count)))
      .catch(() => { /* non-critical */ })
  }, [isAuthenticated, dispatch])
}
