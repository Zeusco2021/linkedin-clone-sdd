import http from './httpClient'

export type SearchType = 'users' | 'jobs' | 'companies' | 'posts'

export interface SearchResult {
  type: SearchType
  id: number
  title: string
  subtitle?: string
  imageUrl?: string
}

export const searchApi = {
  search: (query: string, type?: SearchType, page = 0) =>
    http.get<{ content: SearchResult[]; totalElements: number; last: boolean }>(
      '/search',
      { params: { q: query, type, page, size: 20 } }
    ).then(r => r.data as { content: SearchResult[]; totalElements: number; last: boolean }),
}
