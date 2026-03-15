import { useEffect, useRef, useCallback } from 'react'
import { useAppSelector } from '../store/hooks'

type MessageHandler = (data: unknown) => void

export function useWebSocket(path: string, onMessage: MessageHandler) {
  const user = useAppSelector(s => s.auth.user)
  const wsRef = useRef<WebSocket | null>(null)
  const reconnectTimer = useRef<ReturnType<typeof setTimeout> | null>(null)

  const connect = useCallback(() => {
    if (!user?.accessToken) return
    const base = (import.meta.env.VITE_WS_URL ?? 'ws://localhost:8080').replace(/\/$/, '')
    const url = `${base}${path}?token=${user.accessToken}`
    const ws = new WebSocket(url)
    wsRef.current = ws

    ws.onmessage = (e) => {
      try { onMessage(JSON.parse(e.data)) } catch { /* ignore */ }
    }

    ws.onclose = () => {
      reconnectTimer.current = setTimeout(connect, 3000)
    }

    ws.onerror = () => ws.close()
  }, [user?.accessToken, path, onMessage])

  useEffect(() => {
    connect()
    return () => {
      if (reconnectTimer.current) clearTimeout(reconnectTimer.current)
      wsRef.current?.close()
    }
  }, [connect])

  const send = useCallback((data: unknown) => {
    if (wsRef.current?.readyState === WebSocket.OPEN) {
      wsRef.current.send(JSON.stringify(data))
    }
  }, [])

  return { send }
}
