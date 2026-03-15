import http from './httpClient'

export interface UserProfile {
  userId: number
  email: string
  fullName: string
  headline?: string
  about?: string
  location?: string
  profilePhoto?: string
  bannerPhoto?: string
  websiteUrl?: string
  openToWork: boolean
  skills: string[]
  experiences: Experience[]
  educations: Education[]
}

export interface Experience {
  id: number
  title: string
  companyName: string
  location?: string
  startDate: string
  endDate?: string
  current: boolean
  description?: string
}

export interface Education {
  id: number
  institution: string
  degree?: string
  fieldStudy?: string
  startYear?: number
  endYear?: number
}

export const userApi = {
  getProfile:    (userId: number) => http.get<UserProfile>(`/users/${userId}`).then(r => r.data),
  updateProfile: (userId: number, data: Partial<UserProfile>) =>
    http.put<UserProfile>(`/users/${userId}`, data).then(r => r.data),
  updateSkills:  (userId: number, skills: string[]) =>
    http.put<UserProfile>(`/users/${userId}/skills`, { skills }).then(r => r.data),
  addExperience: (userId: number, exp: Omit<Experience, 'id'>) =>
    http.post<UserProfile>(`/users/${userId}/experience`, exp).then(r => r.data),
  getConnections: (userId: number, page = 0) =>
    http.get(`/users/${userId}/connections`, { params: { page, size: 20 } }).then(r => r.data),
  getSuggestions: (userId: number) =>
    http.get<UserProfile[]>(`/users/${userId}/suggestions`).then(r => r.data),
  requestConnection: (userId: number, targetId: number) =>
    http.post(`/users/${userId}/connections/${targetId}`).then(r => r.data),
  acceptConnection: (userId: number, connectionId: number) =>
    http.put(`/users/${userId}/connections/${connectionId}/accept`).then(r => r.data),
}
