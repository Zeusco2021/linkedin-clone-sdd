import http from './httpClient'

export interface Post {
  id: number
  authorId: number
  content: string
  mediaUrl?: string
  mediaType?: string
  visibility: string
  createdAt: string
  updatedAt: string
  reactionCount: number
  commentCount: number
  reactionsByType: Record<string, number>
  topComments: Comment[]
}

export interface Comment {
  id: number
  authorId: number
  content: string
  createdAt: string
  replyCount: number
}

export interface PageResponse<T> {
  content: T[]
  totalElements: number
  totalPages: number
  number: number
  size: number
  last: boolean
}

export const postApi = {
  getFeed: (page = 0) =>
    http.get<PageResponse<Post>>('/feed', { params: { page, size: 20 } }).then(r => r.data),
  getTrending: (page = 0) =>
    http.get<PageResponse<Post>>('/feed/trending', { params: { page, size: 10 } }).then(r => r.data),
  getPost: (postId: number) =>
    http.get<Post>(`/posts/${postId}`).then(r => r.data),
  createPost: (data: { content: string; mediaUrl?: string; visibility?: string }, idempotencyKey: string) =>
    http.post<Post>('/posts', data, { headers: { 'Idempotency-Key': idempotencyKey } }).then(r => r.data),
  updatePost: (postId: number, content: string) =>
    http.put<Post>(`/posts/${postId}`, { content }).then(r => r.data),
  deletePost: (postId: number) =>
    http.delete(`/posts/${postId}`),
  addReaction: (postId: number, type: string) =>
    http.post(`/posts/${postId}/reactions`, { type }),
  addComment: (postId: number, content: string, parentId?: number) =>
    http.post(`/posts/${postId}/comments`, { content, parentId }),
}
