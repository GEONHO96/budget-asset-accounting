import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { authApi } from '@/api/auth'
import { tokenStore } from '@/api/client'
import type { UserInfo } from '@/types/domain'

const USER_STORAGE_KEY = 'arca.user'

/**
 * 인증 스토어. 토큰은 localStorage 에 저장해서 새로고침 시에도 유지.
 */
export const useAuthStore = defineStore('auth', () => {
  const user = ref<UserInfo | null>(loadUser())
  const isAuthenticated = computed(() => user.value !== null && tokenStore.get() !== null)

  async function login(email: string, password: string) {
    const response = await authApi.login(email, password)
    tokenStore.set(response.accessToken)
    user.value = response.user
    localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(response.user))
    return response
  }

  function logout() {
    tokenStore.clear()
    localStorage.removeItem(USER_STORAGE_KEY)
    user.value = null
  }

  return { user, isAuthenticated, login, logout }
})

function loadUser(): UserInfo | null {
  try {
    const raw = localStorage.getItem(USER_STORAGE_KEY)
    return raw ? (JSON.parse(raw) as UserInfo) : null
  } catch {
    return null
  }
}
