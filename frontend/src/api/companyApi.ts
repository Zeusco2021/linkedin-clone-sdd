import http from './httpClient'

export interface Company {
  id: number
  name: string
  industry?: string
  description?: string
  website?: string
  logoUrl?: string
  bannerUrl?: string
  followerCount: number
  employeeCount: number
  isFollowing: boolean
}

export const companyApi = {
  getCompany: (id: number) =>
    http.get<Company>(`/companies/${id}`).then((r: { data: Company }) => r.data),
  follow: (id: number) =>
    http.post(`/companies/${id}/follow`),
  unfollow: (id: number) =>
    http.delete(`/companies/${id}/follow`),
}
