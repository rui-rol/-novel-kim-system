import request from '../utils/request'

export const chapterListApi = (cid) => request.get(`/api/chapter/list/${cid}`)
export const chapterSaveApi = (data) => request.post('/api/chapter/save', data)
export const characterStatusApi = (cid) => request.get(`/api/character/status/${cid}`)
