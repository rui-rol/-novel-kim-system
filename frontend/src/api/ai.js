import request from '../utils/request'

const LONG_TIMEOUT = 120000

export const aiChatSendApi = (data) => request.post('/api/ai/chat/send', data, { timeout: LONG_TIMEOUT })
export const aiChatRecordApi = (cid) => request.get(`/api/ai/chat/record/${cid}`, { timeout: LONG_TIMEOUT })
export const aiChatSyncApi = (data) => request.post('/api/ai/chat/adjust/sync', data, { timeout: LONG_TIMEOUT })

export const aiWriteContinueApi = (data) => request.post('/api/ai/write/continue', data, { timeout: LONG_TIMEOUT })
export const aiWritePolishApi = (data) => request.post('/api/ai/write/polish', data, { timeout: LONG_TIMEOUT })
