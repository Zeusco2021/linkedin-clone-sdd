import http from './httpClient'
import type { AuthUser } from '../store/slices/authSlice'

export const authApi = {
  login: async (data: { email: string; password: string }): Promise<AuthUser> => {
    const res = await http.post('/auth/login', data)
    return {
      userId:       String(res.data.userId),
      email:        res.data.email,
      accessToken:  res.data.accessToken,
      refreshToken: res.data.refreshToken,
    }
  },

  register: async (data: { email: string; password: string; fullName: string }): Promise<AuthUser> => {
    const res = await http.post('/auth/register', data)
    return {
      userId:       String(res.data.userId),
      email:        res.data.email,
      accessToken:  res.data.accessToken,
      refreshToken: res.data.refreshToken,
    }
  },

  logout: () => http.post('/auth/logout'),

  getOAuthUrl: (provider: 'google' | 'github') =>
    `${import.meta.env.VITE_API_URL ?? '/api'}/auth/oauth2/${provider}`,
}
