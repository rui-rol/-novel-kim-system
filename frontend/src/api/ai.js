import request from '../utils/request'

export const aiChatSendApi = (data) => request.post('/api/ai/chat/send', data)
export const aiChatRecordApi = (cid) => request.get(`/api/ai/chat/record/${cid}`)
export const aiChatSyncApi = (data) => request.post('/api/ai/chat/adjust/sync', data)

export const aiWriteContinueApi = (data) => request.post('/api/ai/write/continue', data)
export const aiWritePolishApi = (data) => request.post('/api/ai/write/polish', data)
