import axios from 'axios'

const options = { baseURL: '/api', timeout: 10000, withCredentials: true, withXSRFToken: false }
const csrfClient = axios.create(options)
const request = axios.create(options)

// Request a fresh masked token before each mutation. No token or password is stored in localStorage.
request.interceptors.request.use(async (config) => {
  const method = (config.method || 'get').toLowerCase()
  if (!['get', 'head', 'options', 'trace'].includes(method)) {
    const { data: result } = await csrfClient.get('/session/csrf')
    if (result.code !== 'OK' || !result.data?.token || !result.data?.headerName) {
      throw new Error('无法获取安全校验令牌，请刷新重试')
    }
    config.headers.set(result.data.headerName, result.data.token)
  }
  return config
})

request.interceptors.response.use(
  (response) => {
    const result = response.data
    // Preserve the raw response of existing development-only diagnostics.
    if (result?.code && result.code !== 'OK') {
      const error = new Error(result.message || '操作失败')
      error.code = result.code
      throw error
    }
    return result
  },
  (error) => {
    const result = error.response?.data
    if (result?.message) error.message = result.message
    return Promise.reject(error)
  },
)

export default request
