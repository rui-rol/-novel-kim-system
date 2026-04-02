import axios from 'axios'
import { useAuthStore } from '../store/auth'
import { ElMessage } from 'element-plus'

// 统一请求实例：集中管理 baseURL、超时、鉴权与错误处理。
const request = axios.create({
  baseURL: import.meta.env.VITE_API_BASE || 'http://localhost:8086',
  timeout: 20000
})

// 请求拦截：自动附带 JWT。
request.interceptors.request.use((config) => {
  const auth = useAuthStore()
  if (auth.token) {
    config.headers.Authorization = `Bearer ${auth.token}`
  }
  return config
})

// 响应拦截：统一处理业务码与 401 失效跳转。
request.interceptors.response.use(
  (response) => {
    const res = response.data
    if (res.code !== 200) {
      ElMessage.error(res.msg || '请求失败')
      return Promise.reject(new Error(res.msg || '请求失败'))
    }
    return res.data
  },
  (error) => {
    const msg = error?.response?.data?.msg || error.message || '网络错误'
    if (error?.response?.status === 401) {
      const auth = useAuthStore()
      auth.logout()
      window.location.href = '/login'
    }
    ElMessage.error(msg)
    return Promise.reject(error)
  }
)

export default request
