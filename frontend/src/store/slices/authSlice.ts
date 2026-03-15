import { createSlice, createAsyncThunk, PayloadAction } from '@reduxjs/toolkit'
import { authApi } from '../../api/authApi'

export interface AuthUser {
  userId: string
  email: string
  accessToken: string
  refreshToken: string
}

interface AuthState {
  user: AuthUser | null
  isAuthenticated: boolean
  loading: boolean
  error: string | null
}

const stored = localStorage.getItem('auth')
const initialState: AuthState = {
  user:            stored ? JSON.parse(stored) : null,
  isAuthenticated: !!stored,
  loading:         false,
  error:           null,
}

export const login = createAsyncThunk(
  'auth/login',
  async (credentials: { email: string; password: string }, { rejectWithValue }) => {
    try {
      return await authApi.login(credentials)
    } catch (err: any) {
      return rejectWithValue(err.response?.data?.message ?? 'Error al iniciar sesión')
    }
  },
)

export const register = createAsyncThunk(
  'auth/register',
  async (data: { email: string; password: string; fullName: string }, { rejectWithValue }) => {
    try {
      return await authApi.register(data)
    } catch (err: any) {
      return rejectWithValue(err.response?.data?.message ?? 'Error al registrarse')
    }
  },
)

const authSlice = createSlice({
  name: 'auth',
  initialState,
  reducers: {
    logout(state) {
      state.user            = null
      state.isAuthenticated = false
      localStorage.removeItem('auth')
    },
    setTokens(state, action: PayloadAction<{ accessToken: string; refreshToken: string }>) {
      if (state.user) {
        state.user.accessToken  = action.payload.accessToken
        state.user.refreshToken = action.payload.refreshToken
        localStorage.setItem('auth', JSON.stringify(state.user))
      }
    },
  },
  extraReducers: (builder) => {
    builder
      .addCase(login.pending,    (s) => { s.loading = true;  s.error = null })
      .addCase(login.fulfilled,  (s, a) => {
        s.loading = false; s.user = a.payload; s.isAuthenticated = true
        localStorage.setItem('auth', JSON.stringify(a.payload))
      })
      .addCase(login.rejected,   (s, a) => { s.loading = false; s.error = a.payload as string })
      .addCase(register.pending,   (s) => { s.loading = true;  s.error = null })
      .addCase(register.fulfilled, (s, a) => {
        s.loading = false; s.user = a.payload; s.isAuthenticated = true
        localStorage.setItem('auth', JSON.stringify(a.payload))
      })
      .addCase(register.rejected,  (s, a) => { s.loading = false; s.error = a.payload as string })
  },
})

export const { logout, setTokens } = authSlice.actions
export default authSlice.reducer
