/**
 * 后端真实 REST API 适配层（Spring Boot 3.3 /api/v1）
 * - 每个浏览器标签页/窗口的 JWT 令牌严格隔离存储在 sessionStorage，互不覆盖
 * - 任意业务接口返回 HTTP 401 时，自动清理当前窗口失效令牌并回调跳回登录页
 */

const TOKEN_KEY = 'stoma_jwt_token_v1'
const API_BASE = (import.meta.env.VITE_API_BASE || '').replace(/\/$/, '')

let unauthorizedHandler = null

export function setUnauthorizedHandler(fn) {
  unauthorizedHandler = fn
}

export function isLocalBackendEnv() {
  if (import.meta.env.VITE_API_BASE) return true
  const h = window.location.hostname
  if (['localhost', '127.0.0.1'].includes(h)) return true
  // 局域网 / 校园网 / 虚拟局域网 IP 访问时均通过 Vite /api 代理直连本机 Spring Boot 后端
  return /^\d{1,3}(\.\d{1,3}){3}$/.test(h)
}

export function getSavedToken() {
  try {
    // 只读当前窗口独立的 sessionStorage，绝不回读跨窗口共享的 localStorage
    return sessionStorage.getItem(TOKEN_KEY) || ''
  } catch {
    return ''
  }
}

export function setSavedToken(token) {
  try {
    if (token) {
      sessionStorage.setItem(TOKEN_KEY, token)
    } else {
      sessionStorage.removeItem(TOKEN_KEY)
    }
    localStorage.removeItem(TOKEN_KEY)
  } catch {}
}

export function hasBackendAuth() {
  return Boolean(getSavedToken())
}

export function toIsoDateTime(str) {
  if (!str) return null
  const s = String(str).trim().replace(' ', 'T')
  if (/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}/.test(s)) return s.slice(0, 19)
  if (/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/.test(s)) return s + ':00'
  return s
}

export function safeParseJson(val, fallback) {
  if (val === null || val === undefined) return fallback
  if (typeof val !== 'string') return val
  try { return JSON.parse(val) } catch { return fallback }
}

export async function apiRequest(path, { method = 'GET', body, token } = {}) {
  const headers = { 'Content-Type': 'application/json' }
  const authToken = token || getSavedToken()
  if (authToken) {
    headers.Authorization = `Bearer ${authToken}`
  }

  let resp
  try {
    resp = await fetch(`${API_BASE}${path}`, {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    })
  } catch (netErr) {
    const err = new Error('后端服务未连接')
    err.isNetworkError = true
    throw err
  }

  const json = await resp.json().catch(() => ({ code: resp.status, message: resp.statusText }))
  if (!resp.ok || json.code !== 0) {
    // 非登录接口遇到 401：说明令牌过期或数据库会话已重置，立刻清理当前窗口会话并回到登录页
    if (resp.status === 401 && !path.startsWith('/api/v1/auth/login') && !path.startsWith('/api/v1/auth/logout')) {
      setSavedToken('')
      if (typeof unauthorizedHandler === 'function') {
        unauthorizedHandler(json.message || '登录会话已失效，请重新登录')
      }
    }
    const err = new Error(json.message || `请求失败 (${resp.status})`)
    err.status = resp.status
    err.code = json.code
    throw err
  }
  return json.data
}

/** 仅在当前窗口拥有真实 JWT 令牌时调用后端 */
export async function syncIfConnected(fn) {
  if (!hasBackendAuth()) return { synced: false, data: null }
  const data = await fn()
  return { synced: true, data }
}

export const backendApi = {
  // 健康与认证
  health: () => apiRequest('/api/v1/health'),
  login: (username, password) => apiRequest('/api/v1/auth/login', { method: 'POST', body: { username, password } }),
  logout: () => apiRequest('/api/v1/auth/logout', { method: 'POST' }),
  profile: () => apiRequest('/api/v1/auth/profile'),

  // 课次 9-10：科室、医护（联建账号）、用户管理、角色与限时专项授权、字典审计
  listDepartments: () => apiRequest('/api/v1/departments'),
  createDepartment: (payload) => apiRequest('/api/v1/departments', { method: 'POST', body: payload }),
  updateDepartmentStatus: (id, status) => apiRequest(`/api/v1/departments/${id}/status`, { method: 'PUT', body: { status } }),

  listStaff: () => apiRequest('/api/v1/staff'),
  createStaff: (payload) => apiRequest('/api/v1/staff', { method: 'POST', body: payload }),
  updateStaffStatus: (id, status) => apiRequest(`/api/v1/staff/${id}/status`, { method: 'PUT', body: { status } }),

  listUsers: () => apiRequest('/api/v1/users'),
  updateUserStatus: (id, status) => apiRequest(`/api/v1/users/${id}/status`, { method: 'PUT', body: { status } }),
  resetUserPassword: (id) => apiRequest(`/api/v1/users/${id}/reset-password`, { method: 'POST' }),

  listRoles: () => apiRequest('/api/v1/roles'),
  listMethods: () => apiRequest('/api/v1/methods'),
  createMethod: (name) => apiRequest('/api/v1/methods', { method: 'POST', body: { name } }),
  updateMethodStatus: (id, status) => apiRequest(`/api/v1/methods/${id}/status`, { method: 'PUT', body: { status } }),

  listAuthorizations: () => apiRequest('/api/v1/authorizations'),
  grantAuthorization: (payload) => apiRequest('/api/v1/authorizations', { method: 'POST', body: payload }),
  revokeAuthorization: (id) => apiRequest(`/api/v1/authorizations/${id}/revoke`, { method: 'PUT' }),

  // 绑定与患者档案（含家属与手术聚合）
  issueBindCode: (patientId) => apiRequest('/api/v1/bind-codes', { method: 'POST', body: { patientId } }),
  verifyBindCode: (code) => apiRequest(`/api/v1/bind-codes/verify?code=${encodeURIComponent(code)}`),
  activatePatient: (payload) => apiRequest('/api/v1/bind-codes/activate', { method: 'POST', body: payload }),
  listChanges: () => apiRequest('/api/v1/changes'),
  createChange: (payload) => apiRequest('/api/v1/changes', { method: 'POST', body: payload }),
  reviewChange: (id, approved, opinion) => apiRequest(`/api/v1/changes/${id}/review`, { method: 'PUT', body: { approved, opinion } }),

  listPatients: (keyword = '') => apiRequest(`/api/v1/patients${keyword ? `?keyword=${encodeURIComponent(keyword)}` : ''}`),
  getPatientArchive: (id) => apiRequest(`/api/v1/patients/${id}/archive`),
  createPatient: (payload) => apiRequest('/api/v1/patients', { method: 'POST', body: payload }),
  updatePatient: (id, payload) => apiRequest(`/api/v1/patients/${id}`, { method: 'PUT', body: payload }),

  // 课次 11 & 课次 15：临床评估、手术登记、出院宣教、量表与题目、随访计划执行与记录
  listAssessments: (patientId) => apiRequest(`/api/v1/assessments?patientId=${patientId}`),
  saveAssessment: (payload) => apiRequest('/api/v1/assessments', { method: 'POST', body: payload }),
  listSurgeries: (patientId) => apiRequest(`/api/v1/surgeries${patientId ? `?patientId=${patientId}` : ''}`),
  createSurgery: (payload) => apiRequest('/api/v1/surgeries', { method: 'POST', body: payload }),
  listTeachings: (patientId) => apiRequest(`/api/v1/teachings?patientId=${patientId}`),
  createTeaching: (payload) => apiRequest('/api/v1/teachings', { method: 'POST', body: payload }),
  listPlans: (surgeryId) => apiRequest(`/api/v1/plans${surgeryId ? `?surgeryId=${surgeryId}` : ''}`),
  recordAttempt: (planId, payload) => apiRequest(`/api/v1/plans/${planId}/attempts`, { method: 'POST', body: payload }),
  submitResult: (attemptId, payload) => apiRequest(`/api/v1/attempts/${attemptId}/result`, { method: 'POST', body: payload }),
  listScaleRecords: (attemptId) => apiRequest(`/api/v1/scale-records?attemptId=${attemptId}`),
  saveScaleRecord: (payload) => apiRequest('/api/v1/scale-records', { method: 'POST', body: payload }),
  deleteScaleRecord: (id) => apiRequest(`/api/v1/scale-records/${id}`, { method: 'DELETE' }),

  listScales: () => apiRequest('/api/v1/scales'),
  createScale: (payload) => apiRequest('/api/v1/scales', { method: 'POST', body: payload }),
  updateScale: (id, payload) => apiRequest(`/api/v1/scales/${id}`, { method: 'PUT', body: payload }),
  listAdminFollowupPlans: (state) => apiRequest(`/api/v1/admin/followup-plans${state !== undefined && state !== '' ? `?state=${state}` : ''}`),
  listAdminFollowupRecords: () => apiRequest('/api/v1/admin/followup-records'),
  updatePlanState: (id, state, reason) => apiRequest(`/api/v1/plans/${id}/state`, { method: 'PUT', body: { state, reason } }),
  generatePlans: (surgeryId) => apiRequest('/api/v1/plans/generate', { method: 'POST', body: { surgeryId } }),
  correctDischargeDate: (surgeryId, dischargeDate, reason) =>
    apiRequest(`/api/v1/surgeries/${surgeryId}/discharge`, { method: 'PUT', body: { dischargeDate, reason } }),

  // 课次 12：满意度问卷与题目管理、宣教维护推送、公益活动与成果展示
  listArticles: () => apiRequest('/api/v1/articles'),
  createArticle: (payload) => apiRequest('/api/v1/articles', { method: 'POST', body: payload }),
  updateArticle: (id, payload) => apiRequest(`/api/v1/articles/${id}`, { method: 'PUT', body: payload }),
  updateArticleState: (id, state) => apiRequest(`/api/v1/articles/${id}/state`, { method: 'PUT', body: { state } }),
  pushArticle: (articleId, patientId) => apiRequest('/api/v1/pushes', { method: 'POST', body: { articleId, patientId } }),
  listPushes: (patientId) => apiRequest(`/api/v1/pushes${patientId ? `?patientId=${patientId}` : ''}`),
  markPushRead: (id) => apiRequest(`/api/v1/pushes/${id}/read`, { method: 'PUT' }),

  listActivities: () => apiRequest('/api/v1/activities'),
  createActivity: (payload) => apiRequest('/api/v1/activities', { method: 'POST', body: payload }),
  signupActivity: (id) => apiRequest(`/api/v1/activities/${id}/signup`, { method: 'POST' }),
  cancelActivity: (id) => apiRequest(`/api/v1/activities/${id}/cancel`, { method: 'POST' }),
  listActivityRegistrations: (id) => apiRequest(`/api/v1/activities/${id}/registrations`),
  markAttendance: (regId, attended) => apiRequest(`/api/v1/registrations/${regId}/attend`, { method: 'PUT', body: { attended } }),
  saveActivitySummary: (id, payload) => apiRequest(`/api/v1/activities/${id}/summary`, { method: 'PUT', body: payload }),

  listSurveys: () => apiRequest('/api/v1/surveys'),
  createSurvey: (payload) => apiRequest('/api/v1/surveys', { method: 'POST', body: payload }),
  updateSurvey: (id, payload) => apiRequest(`/api/v1/surveys/${id}`, { method: 'PUT', body: payload }),
  listEnrichedInvitations: () => apiRequest('/api/v1/invitations/enriched'),
  dispatchSurvey: (surveyId, followupPlanId) => apiRequest('/api/v1/invitations', { method: 'POST', body: { surveyId, followupPlanId } }),
  respondSurvey: (invitationId, answersJson) => apiRequest(`/api/v1/invitations/${invitationId}/respond`, { method: 'POST', body: { answersJson } }),
  surveyStats: (id) => apiRequest(`/api/v1/surveys/${id}/stats`),

  listReports: (patientId) => apiRequest(`/api/v1/reports${patientId ? `?patientId=${patientId}` : ''}`),
  generateReport: (surgeryId, cutoff) => apiRequest('/api/v1/reports', { method: 'POST', body: { surgeryId, cutoff } }),

  // 课次 13-14：大模型选择、知识库切片构建、提示词迭代优化、在线调试沙盒、工单转派
  getAiConfig: () => apiRequest('/api/v1/ai/config'),
  updateAiConfig: (payload) => apiRequest('/api/v1/ai/config', { method: 'PUT', body: payload }),
  testAiConnection: () => apiRequest('/api/v1/ai/test-connection', { method: 'POST' }),
  debugAiRag: (question, promptOverride = '') =>
    apiRequest('/api/v1/ai/debug', { method: 'POST', body: { question, promptOverride } }),
  listAiQuestions: () => apiRequest('/api/v1/ai/questions'),
  askAi: (question, threadNo = '') =>
    apiRequest('/api/v1/ai/questions', { method: 'POST', body: { question, threadNo } }),

  listKnowledge: () => apiRequest('/api/v1/knowledge'),
  createKnowledge: (payload) => apiRequest('/api/v1/knowledge', { method: 'POST', body: payload }),
  activateKnowledge: (id) => apiRequest(`/api/v1/knowledge/${id}/activate`, { method: 'PUT' }),

  listPrompts: () => apiRequest('/api/v1/prompts'),
  createPrompt: (payload) => apiRequest('/api/v1/prompts', { method: 'POST', body: payload }),
  activatePrompt: (id) => apiRequest(`/api/v1/prompts/${id}/activate`, { method: 'PUT' }),

  listTickets: () => apiRequest('/api/v1/tickets'),
  createTicket: (payload) => apiRequest('/api/v1/tickets', { method: 'POST', body: payload }),
  acceptTicket: (id) => apiRequest(`/api/v1/tickets/${id}/accept`, { method: 'PUT' }),
  replyTicket: (id, reply) => apiRequest(`/api/v1/tickets/${id}/reply`, { method: 'PUT', body: { reply } }),
  closeTicket: (id) => apiRequest(`/api/v1/tickets/${id}/close`, { method: 'PUT' }),
  transferTicket: (id, targetStaffId, reason) =>
    apiRequest(`/api/v1/tickets/${id}/transfer`, { method: 'PUT', body: { targetStaffId, reason } }),

  // 监控与审计
  listNotices: () => apiRequest('/api/v1/notices'),
  retryNotice: (id) => apiRequest(`/api/v1/notices/${id}/retry`, { method: 'POST' }),
  listAudits: () => apiRequest('/api/v1/audits'),

  // 实训演示专用：管理员一键自动重导 db/init.sql + patch_demo_data.sql 恢复 MySQL 初始状态
  resetDemoDatabase: () => apiRequest('/api/v1/admin/demo/reset', { method: 'POST' }),
}
