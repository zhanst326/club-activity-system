import request from '@/utils/request'

export async function login(account, password) {
  return (await request.post('/session', { account, password })).data
}

export async function getSession() {
  return (await request.get('/session')).data
}

export async function logout() {
  return request.post('/session/logout')
}
