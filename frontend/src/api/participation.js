import request from '@/utils/request'
export const state = async id => (await request.get(`/activities/${id}/participation`)).data
export const register = async id => (await request.post(`/activities/${id}/registrations`)).data
export const cancelRegistration = async id => (await request.post(`/registrations/${id}/cancel`)).data
export const checkin = async (id, code) => (await request.post(`/activities/${id}/checkins`, {code})).data
export const mine = async params => (await request.get('/registrations/mine', {params})).data
export const members = async (id, params) => (await request.get(`/activities/${id}/registrations`, {params})).data
export const summary = async id => (await request.get(`/activities/${id}/checkin-summary`)).data
export const closeActivity = async id => (await request.post(`/activities/${id}/close`)).data
export const requestQuota = async (id, newCapacity) => (await request.post(`/activities/${id}/quota-requests`, {newCapacity})).data
export const quotas = async (admin, params) => (await request.get(admin?'/quota-requests':'/quota-requests/mine', {params})).data
export const decideQuota = async (id, decision, opinion) => (await request.post(`/quota-requests/${id}/decision`, {decision,opinion})).data
export async function exportMembers(id) {
  let csv
  try { csv = await request.get(`/activities/${id}/registrations/export`, {responseType:'text'}) } catch (e) {
    if (typeof e.response?.data === 'string') { try { const result=JSON.parse(e.response.data); if(result.message)e.message=result.message } catch { /* non-JSON error */ } }
    throw e
  }
  const url=URL.createObjectURL(new Blob([csv],{type:'text/csv;charset=utf-8'}))
  const a=document.createElement('a');a.href=url;a.download=`registrations-${id}.csv`;a.click();setTimeout(()=>URL.revokeObjectURL(url),1000)
}
