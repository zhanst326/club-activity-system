import request from '@/utils/request'
export const semesters = async () => (await request.get('/me/credits/semesters')).data
export const mine = async params => (await request.get('/me/credits', { params })).data
export const anomalies = async params => (await request.get('/credits/anomalies', { params })).data
export const correct = async data => (await request.post('/credits/corrections', data)).data
