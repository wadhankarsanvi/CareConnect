import axios from 'axios'

const api = axios.create({ baseURL: `${import.meta.env.VITE_API_BASE_URL || ''}/api/v1` })

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('cc_token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

api.interceptors.response.use(
  (r) => r,
  (err) => {
    if (err.response?.status === 401 && !err.config.url.includes('/auth/login')) {
      localStorage.removeItem('cc_token')
      window.location.assign('/login')
    }
    return Promise.reject(err)
  },
)

export const errorMessage = (err) =>
  err?.response?.data?.error?.message || err?.message || 'Something went wrong'

export default api
