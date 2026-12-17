import request from '@/utils/request'
export const activities = async params => (await request.get('/review-activities', { params })).data
export const own = async id => (await request.get(`/activities/${id}/reviews/mine`)).data
export const submit = async (id, data) => (await request.post(`/activities/${id}/reviews`, data)).data
export const feedback = async (id, params) => (await request.get(`/activities/${id}/reviews`, { params })).data
export const hide = async id => (await request.patch(`/reviews/${id}/visibility`, { visible: false })).data
