import http from './httpClient'

export interface Conversation {
  id: number
  participantIds: number[]
  lastMessage?: string
  lastMessageAt?: string
  unreadCount: number
}

export interface Message {
  id: number
  conversationId: number
  senderId: number
  content: string
  createdAt: string
  deletedAt?: string
}

export const messagingApi = {
  getConversations: () =>
    http.get<Conversation[]>('/conversations').then(r => r.data as Conversation[]),
  getMessages: (conversationId: number, cursor?: string) =>
    http.get<{ content: Message[]; nextCursor?: string }>(`/conversations/${conversationId}/messages`, {
      params: cursor ? { cursor } : {},
    }).then(r => r.data as { content: Message[]; nextCursor?: string }),
  sendMessage: (conversationId: number, content: string, idempotencyKey: string) =>
    http.post<Message>(`/conversations/${conversationId}/messages`, { content }, {
      headers: { 'Idempotency-Key': idempotencyKey },
    }).then(r => r.data as Message),
  markRead: (messageId: number) =>
    http.put(`/messages/${messageId}/read`),
  deleteMessage: (messageId: number) =>
    http.delete(`/messages/${messageId}`),
}
