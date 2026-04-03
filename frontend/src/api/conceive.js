import request from '../utils/request'

export const conceiveGenerateApi = (data) => request.post('/api/conceive/generate', data)
export const conceiveSaveApi = (data) => request.post('/api/conceive/save', data)
export const conceiveHistoryApi = () => request.get('/api/conceive/history')
export const conceiveDetailApi = (id) => request.get(`/api/conceive/detail/${id}`)
export const conceiveDeleteApi = (id) => request.delete(`/api/conceive/${id}`)
