import http from './httpClient'

export interface Job {
  id: number
  title: string
  companyId: number
  companyName: string
  location?: string
  remote: boolean
  employmentType: string
  salaryMin?: number
  salaryMax?: number
  description: string
  requirements?: string
  status: string
  createdAt: string
}

export interface JobFilters {
  title?: string
  location?: string
  remote?: boolean
  employmentType?: string
  companyId?: number
  page?: number
  size?: number
}

export const jobApi = {
  getJobs: (filters: JobFilters = {}) =>
    http.get('/jobs', { params: { ...filters, size: filters.size ?? 20 } }).then(r => r.data),
  getJob: (id: number) =>
    http.get<Job>(`/jobs/${id}`).then(r => r.data as Job),
  getRecommendations: () =>
    http.get<Job[]>('/jobs/recommendations').then(r => r.data as Job[]),
  applyToJob: (jobId: number, idempotencyKey: string) =>
    http.post(`/jobs/${jobId}/apply`, {}, { headers: { 'Idempotency-Key': idempotencyKey } }),
}
