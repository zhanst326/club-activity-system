import request from '@/utils/request'
export const listVenues = async (params) => (await request.get('/venues', { params })).data
export const createVenue = async (body) => (await request.post('/venues', body)).data
export const updateVenue = async (id, body) => (await request.patch(`/venues/${id}`, body)).data
export const checkAvailability = async (id, params) => (await request.get(`/venues/${id}/availability`, { params })).data
export const requestBooking = async (body) => (await request.post('/bookings', body)).data
export const listMyBookings = async () => (await request.get('/bookings/mine')).data
export const listDrafts = async () => (await request.get('/activities/drafts')).data
