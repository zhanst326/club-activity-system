import request from '@/utils/request'

export const listClubs = async (params) => (await request.get('/clubs', { params })).data
export const getClub = async (id) => (await request.get(`/clubs/${id}`)).data
export const getSchoolYear = async () => (await request.get('/clubs/school-year')).data.schoolYear
export const listMyClubs = async (params) => (await request.get('/clubs/mine', { params })).data
export const listMyReviews = async (params) => (await request.get('/club-reviews/mine', { params })).data
export const listReviews = async (params) => (await request.get('/club-reviews', { params })).data
export const registerClub = async (data) => (await request.post('/clubs', data)).data
export const updateClub = async (id, data) => (await request.patch(`/clubs/${id}`, data)).data
export const submitAnnual = async (id, data) => (await request.post(`/clubs/${id}/annual-reviews`, data)).data
export const decideReview = async (review, data) => {
  const path = review.kind === 'REGISTER' ? 'club-reviews' : 'annual-reviews'
  return (await request.post(`/${path}/${review.id}/decision`, data)).data
}
