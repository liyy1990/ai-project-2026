import axios from 'axios'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import router from '@/router'

const MAX_SAFE_BIGINT = BigInt(Number.MAX_SAFE_INTEGER)

function safeParseJSON(text) {
  if (typeof text !== 'string') return text
  try {
    const processed = text.replace(
      /("(?:\\.|[^"\\])*"\s*:\s*)(-?\d+)(?=\s*[,}\]])/g,
      (match, prefix, numStr) => {
        try {
          const big = BigInt(numStr)
          if (big > MAX_SAFE_BIGINT || big < -MAX_SAFE_BIGINT) {
            return `${prefix}"${numStr}"`
          }
        } catch {
        }
        return match
      }
    )
    return JSON.parse(processed)
  } catch {
    return JSON.parse(text)
  }
}

/**
 * 构造 fetch 请求头：SSE 走原生 fetch，不经过 axios 拦截器，需手动携带令牌
 * @param {Object} extra 额外的请求头
 * @returns {Object} 合并了 authorization 的请求头
 */
export function authHeaders(extra = {}) {
  const userStore = useUserStore()
  const headers = { ...extra }
  if (userStore.token) {
    headers.authorization = 'Bearer ' + userStore.token
  }
  return headers
}

const service = axios.create({
  baseURL: '/api',
  timeout: 15000,
  paramsSerializer: {
    serialize: (params) => {
      const parts = []
      for (const key in params) {
        const value = params[key]
        if (value === undefined || value === null) continue
        if (Array.isArray(value)) {
          for (const v of value) {
            if (v !== undefined && v !== null && v !== '') {
              parts.push(`${encodeURIComponent(key)}=${encodeURIComponent(String(v))}`)
            }
          }
        } else {
          parts.push(`${encodeURIComponent(key)}=${encodeURIComponent(String(value))}`)
        }
      }
      return parts.join('&')
    }
  },
  transformResponse: [(data) => {
    if (!data || typeof data !== 'string') return data
    try {
      return safeParseJSON(data)
    } catch {
      return data
    }
  }]
})

service.interceptors.request.use(
  (config) => {
    const userStore = useUserStore()
    if (userStore.token) {
      config.headers['authorization'] = 'Bearer ' + userStore.token
    }
    return config
  },
  (error) => {
    return Promise.reject(error)
  }
)

service.interceptors.response.use(
  (response) => {
    const res = response.data
    if (Array.isArray(res) || typeof res !== 'object' || res === null) {
      return res
    }
    if (res.code === undefined) {
      return res
    }
    if (res.code !== 0) {
      ElMessage.error(res.message || '请求失败')
      if (res.code === 40100 || res.code === 40101) {
        const userStore = useUserStore()
        userStore.clearAuth()
        router.push('/login')
      }
      return Promise.reject(new Error(res.message || '请求失败'))
    }
    return res
  },
  (error) => {
    if (error.response) {
      const { status } = error.response
      if (status === 401) {
        const userStore = useUserStore()
        userStore.clearAuth()
        router.push('/login')
        ElMessage.error('登录已过期，请重新登录')
      } else {
        ElMessage.error(error.message || '网络错误')
      }
    } else {
      ElMessage.error('网络连接异常，请检查网络')
    }
    return Promise.reject(error)
  }
)

export default service
