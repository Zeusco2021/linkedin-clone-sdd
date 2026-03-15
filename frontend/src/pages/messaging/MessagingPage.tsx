import { useEffect, useRef, useState, useCallback } from 'react'
import { useTranslation } from 'react-i18next'
import { useAppSelector } from '../../store/hooks'
import { messagingApi, type Conversation, type Message } from '../../api/messagingApi'
import { useWebSocket } from '../../hooks/useWebSocket'
import Avatar from '../../components/ui/Avatar'
import LoadingSpinner from '../../components/ui/LoadingSpinner'

export default function MessagingPage() {
  const { t } = useTranslation()
  const currentUser = useAppSelector(s => s.auth.user)
  const [conversations, setConversations] = useState<Conversation[]>([])
  const [activeConv, setActiveConv] = useState<Conversation | null>(null)
  const [messages, setMessages] = useState<Message[]>([])
  const [messageText, setMessageText] = useState('')
  const [loadingConvs, setLoadingConvs] = useState(true)
  const [loadingMsgs, setLoadingMsgs] = useState(false)
  const [sending, setSending] = useState(false)
  const bottomRef = useRef<HTMLDivElement>(null)

  // Load conversations
  useEffect(() => {
    messagingApi.getConversations()
      .then(setConversations)
      .catch(() => {})
      .finally(() => setLoadingConvs(false))
  }, [])

  // Load messages when conversation changes
  useEffect(() => {
    if (!activeConv) return
    setLoadingMsgs(true)
    messagingApi.getMessages(activeConv.id)
      .then(data => setMessages(data.content))
      .catch(() => {})
      .finally(() => setLoadingMsgs(false))
  }, [activeConv])

  // Scroll to bottom on new messages
  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [messages])

  // WebSocket for real-time messages
  const handleWsMessage = useCallback((data: unknown) => {
    const msg = data as Message
    if (msg.conversationId === activeConv?.id) {
      setMessages(prev => [...prev, msg])
    }
    setConversations(prev => prev.map(c =>
      c.id === msg.conversationId
        ? { ...c, lastMessage: msg.content, lastMessageAt: msg.createdAt }
        : c
    ))
  }, [activeConv?.id])

  useWebSocket('/ws/messaging', handleWsMessage)

  const handleSend = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!activeConv || !messageText.trim() || sending) return
    const text = messageText.trim()
    setMessageText('')
    setSending(true)
    try {
      const idempotencyKey = `${currentUser?.userId}-${Date.now()}`
      const msg = await messagingApi.sendMessage(activeConv.id, text, idempotencyKey)
      setMessages(prev => [...prev, msg])
    } finally {
      setSending(false)
    }
  }

  const otherParticipant = (conv: Conversation) =>
    conv.participantIds.find(id => String(id) !== currentUser?.userId) ?? conv.participantIds[0]

  return (
    <div className="max-w-5xl mx-auto px-4 py-6">
      <div className="bg-white rounded-lg border border-linkedin-border flex h-[calc(100vh-120px)] overflow-hidden">
        {/* Conversation list */}
        <div className="w-72 border-r border-linkedin-border flex flex-col flex-shrink-0">
          <div className="px-4 py-3 border-b border-linkedin-border">
            <h2 className="font-semibold text-linkedin-text">{t('messaging.title')}</h2>
          </div>
          {loadingConvs ? (
            <div className="flex justify-center py-8"><LoadingSpinner /></div>
          ) : conversations.length === 0 ? (
            <p className="text-sm text-linkedin-text-secondary text-center py-8">{t('messaging.noConversations')}</p>
          ) : (
            <ul className="overflow-y-auto flex-1">
              {conversations.map(conv => (
                <li key={conv.id}>
                  <button
                    onClick={() => setActiveConv(conv)}
                    className={`w-full flex items-center gap-3 px-4 py-3 hover:bg-gray-50 text-left transition-colors
                      ${activeConv?.id === conv.id ? 'bg-blue-50' : ''}`}
                  >
                    <Avatar src={undefined} name={String(otherParticipant(conv))} size="md" />
                    <div className="flex-1 min-w-0">
                      <p className="text-sm font-semibold text-linkedin-text truncate">
                        {t('messaging.user')} #{otherParticipant(conv)}
                      </p>
                      {conv.lastMessage && (
                        <p className="text-xs text-linkedin-text-secondary truncate">{conv.lastMessage}</p>
                      )}
                    </div>
                    {conv.unreadCount > 0 && (
                      <span className="bg-linkedin-blue-light text-white text-xs rounded-full h-5 w-5 flex items-center justify-center font-bold flex-shrink-0">
                        {conv.unreadCount}
                      </span>
                    )}
                  </button>
                </li>
              ))}
            </ul>
          )}
        </div>

        {/* Message thread */}
        <div className="flex-1 flex flex-col">
          {!activeConv ? (
            <div className="flex-1 flex items-center justify-center text-sm text-linkedin-text-secondary">
              {t('messaging.selectConversation')}
            </div>
          ) : (
            <>
              <div className="px-4 py-3 border-b border-linkedin-border flex items-center gap-3">
                <Avatar src={undefined} name={String(otherParticipant(activeConv))} size="md" />
                <p className="font-semibold text-linkedin-text text-sm">
                  {t('messaging.user')} #{otherParticipant(activeConv)}
                </p>
              </div>

              <div className="flex-1 overflow-y-auto px-4 py-4 space-y-3">
                {loadingMsgs ? (
                  <div className="flex justify-center py-8"><LoadingSpinner /></div>
                ) : (
                  messages.map(msg => {
                    const isMine = String(msg.senderId) === currentUser?.userId
                    return (
                      <div key={msg.id} className={`flex ${isMine ? 'justify-end' : 'justify-start'}`}>
                        <div className={`max-w-xs lg:max-w-md px-4 py-2 rounded-2xl text-sm
                          ${isMine
                            ? 'bg-linkedin-blue-light text-white rounded-br-sm'
                            : 'bg-gray-100 text-linkedin-text rounded-bl-sm'}`}
                        >
                          {msg.content}
                          <p className={`text-xs mt-1 ${isMine ? 'text-blue-100' : 'text-linkedin-text-secondary'}`}>
                            {new Date(msg.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                          </p>
                        </div>
                      </div>
                    )
                  })
                )}
                <div ref={bottomRef} />
              </div>

              <form onSubmit={handleSend} className="px-4 py-3 border-t border-linkedin-border flex gap-2">
                <input
                  type="text"
                  value={messageText}
                  onChange={e => setMessageText(e.target.value)}
                  placeholder={t('messaging.typeMessage')}
                  className="flex-1 border border-linkedin-border rounded-full px-4 py-2 text-sm focus:outline-none focus:border-linkedin-blue-light"
                />
                <button
                  type="submit"
                  disabled={sending || !messageText.trim()}
                  className="bg-linkedin-blue-light text-white rounded-full px-4 py-2 text-sm font-semibold hover:bg-linkedin-blue disabled:opacity-50"
                >
                  {sending ? <LoadingSpinner size="sm" /> : t('common.send')}
                </button>
              </form>
            </>
          )}
        </div>
      </div>
    </div>
  )
}
