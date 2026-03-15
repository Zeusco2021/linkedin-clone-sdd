import { createSlice, PayloadAction } from '@reduxjs/toolkit'

interface UiState {
  unreadNotifications: number
  sidebarOpen: boolean
}

const initialState: UiState = {
  unreadNotifications: 0,
  sidebarOpen: false,
}

const uiSlice = createSlice({
  name: 'ui',
  initialState,
  reducers: {
    setUnreadNotifications(state, action: PayloadAction<number>) {
      state.unreadNotifications = action.payload
    },
    decrementUnread(state) {
      if (state.unreadNotifications > 0) state.unreadNotifications--
    },
    toggleSidebar(state) {
      state.sidebarOpen = !state.sidebarOpen
    },
  },
})

export const { setUnreadNotifications, decrementUnread, toggleSidebar } = uiSlice.actions
export default uiSlice.reducer
