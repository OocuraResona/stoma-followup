/**
 * 后端真实 REST API 适配层（Spring Boot 3.3 /api/v1）
 * - 本地启动 backend 后，前端通过 Vite /api 代理或 VITE_API_BASE 直连真实后端
 * - GitHub Pages 静态预览环境下默认自动使用本地响应式 Mock 数据层，互不干扰
 */

const TOKEN_KEY = 'stoma_jwt_token_v1'
const API_BASE = (import.meta.env.VITE_API_BASE || '').replace(/\/$/, '')

export function getSavedToken() {
  try {
    return localStorage.getItem(TOKEN_KEY) || ''
  } catch {
    return ''
  }
}

export function setSavedToken(token) {
  try {
    if (token) localStorage.setItem(TOKEN_KEY, token)
    else localStorage.removeItem(TOKEN_KEY)
  } catch {}
}

export async function apiRequest(path, { method = 'GET', body, token } = {}) {
  const headers = { 'Content-Type': 'application/json' }
  const authToken = token || getSavedToken()
  if (authToken) {
    headers.Authorization = `Bearer ${authToken}`
  }
  const resp = await fetch(`${API_BASE}${path}`, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  })
  const json = await resp.json().catch(() => ({ code: resp.status, message: resp.statusText }))
  if (!resp.ok || json.code !== 0) {
    throw new Error(json.message || `请求失败 (${resp.status})`)
  }
  return json.data
}

export const backendApi = {
  health: () => apiRequest('/api/v1/health'),
  login: (username, password) => apiRequest('/api/v1/auth/login', { method: 'POST', body: { username, password } }),
  logout: () => apiRequest('/api/v1/auth/logout', { method: 'POST' }),
  profile: () => apiRequest('/api/v1/auth/profile'),

  // 组织与授权
  listDepartments: () => apiRequest('/api/v1/departments'),
  listStaff: () => apiRequest('/api/v1/staff'),
  listAuthorizations: () => apiRequest('/api/v1/authorizations'),
  grantAuthorization: (payload) => apiRequest('/api/v1/authorizations', { method: 'POST', body: payload }),

  // 绑定与患者/随访
  issueBindCode: (patientId) => apiRequest('/api/v1/bind-codes', { method: 'POST', body: { patientId } }),
  verifyBindCode: (code) => apiRequest(`/api/v1/bind-codes/verify?code=${encodeURIComponent(code)}`),
  activatePatient: (payload) => apiRequest('/api/v1/bind-codes/activate', { method: 'POST', body: payload }),
  listPatients: (keyword = '') => apiRequest(`/api/v1/patients${keyword ? `?keyword=${encodeURIComponent(keyword)}` : ''}`),
  createPatient: (payload) => apiRequest('/api/v1/patients', { method: 'POST', body: payload }),
  generatePlans: (surgeryId) => apiRequest('/api/v1/plans/generate', { method: 'POST', body: { surgeryId } }),
  correctDischargeDate: (surgeryId, dischargeDate, reason) =>
    apiRequest(`/api/v1/surgeries/${surgeryId}/discharge`, { method: 'PUT', body: { dischargeDate, reason } }),

  // 临床执行与量表
  listPlans: (surgeryId) => apiRequest(`/api/v1/plans${surgeryId ? `?surgeryId=${surgeryId}` : ''}`),
  listScales: () => apiRequest('/api/v1/scales'),
  recordAttempt: (planId, payload) => apiRequest(`/api/v1/plans/${planId}/attempts`, { method: 'POST', body: payload }),
  submitResult: (attemptId, payload) => apiRequest(`/api/v1/attempts/${attemptId}/result`, { method: 'POST', body: payload }),
  saveScaleRecord: (payload) => apiRequest('/api/v1/scale-records', { method: 'POST', body: payload }),

  // 宣教、AI、工单
  listArticles: () => apiRequest('/api/v1/articles'),
  askAi: (question, threadNo) => apiRequest('/api/v1/ai/questions', { method: 'POST', body: { question, threadNo } }),
  listTickets: () => apiRequest('/api/v1/tickets'),
  createTicket: (payload) => apiRequest('/api/v1/tickets', { method: 'POST', body: payload }),

  // 活动、问卷、报告
  listActivities: () => apiRequest('/api/v1/activities'),
  signupActivity: (id) => apiRequest(`/api/v1/activities/${id}/signup`, { method: 'POST' }),
  cancelActivity: (id) => apiRequest(`/api/v1/activities/${id}/cancel`, { method: 'POST' }),
  listReports: (patientId) => apiRequest(`/api/v1/reports${patientId ? `?patientId=${patientId}` : ''}`),
  generateReport: (surgeryId, cutoff) => apiRequest('/api/v1/reports', { method: 'POST', body: { surgeryId, cutoff } }),
}
