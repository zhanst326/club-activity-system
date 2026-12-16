import { defineStore } from 'pinia'
import { login, getSession, logout } from '@/api/session'

export const useAuthStore = defineStore('auth', {
  state: () => ({ actor: null, initialized: false }),
  actions: {
    async restore() {
      try {
        this.actor = await getSession()
      } catch (error) {
        this.actor = null
        if (error.response?.status !== 401) throw error
      } finally {
        this.initialized = true
      }
    },
    async signIn(account, password) {
      this.actor = await login(account, password)
      this.initialized = true
      return this.actor
    },
    async signOut() {
      await logout()
      this.actor = null
      this.initialized = true
    },
    clear() {
      this.actor = null
      this.initialized = true
    },
  },
})
