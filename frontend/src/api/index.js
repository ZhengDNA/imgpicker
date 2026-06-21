import axios from 'axios'

const api = axios.create({
  baseURL: '/api',
  timeout: 10000
})

// Attach auth token to every request
api.interceptors.request.use(config => {
  const token = localStorage.getItem('imgpicker-token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// Handle 401 responses
api.interceptors.response.use(
  response => response,
  error => {
    if (error.response && error.response.status === 401) {
      localStorage.removeItem('imgpicker-token')
      localStorage.removeItem('imgpicker-user')
      window.location.hash = '#/login'
    }
    return Promise.reject(error)
  }
)

// ---- Auth ----
export function login(username, password) {
  return axios.post('/api/auth/login', { username, password })
}

export function logout() {
  return api.post('/auth/logout')
}

export function listUsers() {
  return api.get('/auth/users')
}

export function addUser(username, password) {
  return api.post('/auth/users', { username, password })
}

export function deleteUser(username) {
  return api.delete(`/auth/users/${encodeURIComponent(username)}`)
}

export function changePassword(oldPassword, newPassword) {
  return api.put('/auth/password', { oldPassword, newPassword })
}

// ---- Helpers for image URLs (append auth token for <img> tags) ----
function authParam() {
  const token = localStorage.getItem('imgpicker-token')
  return token ? `&token=${encodeURIComponent(token)}` : ''
}

// ---- Images ----

export function listImages(page = 1, size = 9) {
  return api.get('/images', { params: { page, size } })
}

export function listImageNames() {
  return api.get('/images/names')
}

export function getImageUrl(name) {
  return `/api/images/file?name=${encodeURIComponent(name)}${authParam()}`
}

export function getThumbUrl(name) {
  return `/api/images/thumb?name=${encodeURIComponent(name)}${authParam()}`
}

export function moveToTrash(name) {
  return api.post('/images/trash', null, { params: { name } })
}

export function listTrash() {
  return api.get('/images/trash')
}

export function getTrashThumbUrl(name) {
  return `/api/images/trash/thumb?name=${encodeURIComponent(name)}${authParam()}`
}

export function getTrashFileUrl(name) {
  return `/api/images/trash/file?name=${encodeURIComponent(name)}${authParam()}`
}

export function permanentDelete(name) {
  return api.delete('/images/trash', { params: { name } })
}

export function restoreFromTrash(name) {
  return api.post('/images/trash/restore', null, { params: { name } })
}

export function permanentDeleteAll() {
  return api.delete('/images/trash/all')
}

export function getConfig() {
  return api.get('/config')
}

export function updateConfig(config) {
  return api.put('/config', config)
}

export function listFolders() {
  return api.get('/config/folders')
}

export function browsePath(path = '') {
  return api.get('/config/browse', { params: { path } })
}

export function ensureThumbnails(names) {
  return api.post('/images/thumbs/ensure', { names })
}
