import request from '../utils/request'

export const registerApi = (data) => request.post('/api/user/register', data)
export const loginApi = (data) => request.post('/api/user/login', data)
export const userInfoApi = () => request.get('/api/user/info')
