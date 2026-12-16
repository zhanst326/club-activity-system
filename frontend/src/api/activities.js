import request from '@/utils/request'
export const browseActivities = async (params) => (await request.get('/activities', { params })).data
export const myActivities = async (params) => (await request.get('/activities/mine', { params })).data
export const adminActivities = async (params) => (await request.get('/activities/admin', { params })).data
export const getActivity = async (id) => (await request.get(`/activities/${id}`)).data
export const editDraft = async (id, body) => (await request.patch(`/activities/${id}/draft`, body)).data
export const submitActivity = async (id, body) => (await request.post(`/activities/${id}/submit`, body)).data
export const decideActivity = async (id, body) => (await request.post(`/activities/${id}/decision`, body)).data
export const cancelActivity = async (id) => (await request.post(`/activities/${id}/cancel`)).data
export const getCheckCode = async (id) => (await request.get(`/activities/${id}/check-code`)).data
export const getShareLink = async (id) => (await request.get(`/activities/${id}/share-link`)).data
export const getMessages = async (params) => (await request.get('/messages', { params })).data
export const readMessage = async (id) => (await request.patch(`/messages/${id}/read`)).data
