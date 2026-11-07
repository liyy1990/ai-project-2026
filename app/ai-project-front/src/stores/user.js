import { defineStore } from 'pinia'
import { ref, computed } from 'vue'

export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem('token') || '')
  const userInfo = ref(JSON.parse(localStorage.getItem('userInfo') || 'null'))

  // 当前用户角色：admin 管理员 / Official 正式用户 / casual 临时用户
  const role = computed(() => userInfo.value?.role || '')
  const isAdmin = computed(() => role.value === 'admin')
  // 未知角色按最小权限（临时用户）处理
  const isCasual = computed(() => !role.value || role.value.toLowerCase() === 'casual')

  function setToken(val) {
    token.value = val
    localStorage.setItem('token', val)
  }

  function setUserInfo(info) {
    userInfo.value = info
    localStorage.setItem('userInfo', JSON.stringify(info))
  }

  function clearAuth() {
    token.value = ''
    userInfo.value = null
    localStorage.removeItem('token')
    localStorage.removeItem('userInfo')
  }

  // 本地解析JWT判断是否已过期，避免带着过期令牌访问接口产生401
  function isTokenExpired() {
    if (!token.value) {
      return true
    }
    try {
      const payload = token.value.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
      const decoded = JSON.parse(atob(payload.padEnd(payload.length + ((4 - (payload.length % 4)) % 4), '=')))
      return !decoded.exp || decoded.exp * 1000 <= Date.now()
    } catch {
      return true
    }
  }

  return {
    token,
    userInfo,
    role,
    isAdmin,
    isCasual,
    isTokenExpired,
    setToken,
    setUserInfo,
    clearAuth
  }
})
