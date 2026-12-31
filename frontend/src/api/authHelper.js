import { backendApi, setSavedToken, isLocalBackendEnv } from './client'

/**
 * 三端统一的登录 / 角色切换 / 退出逻辑（单一事实源）
 * 保证 LoginView、DesktopLayout（管理/医护）、PatientH5Layout（患者）行为 100% 一致，
 * 绝不再出现“界面切换了角色，但 JWT 令牌还是上一个角色”的错位 Bug。
 */
export async function performUnifiedLogin(store, username, password) {
  const uname = String(username || '').trim()
  if (isLocalBackendEnv()) {
    try {
      // 先探活或直接调后端登录；后端不可达时才降级到离线演示
      const remote = await backendApi.login(uname, password)
      setSavedToken(remote.token)
      const pf = remote.profile || {}
      const roleCode = pf.scope === 2 ? 'admin' : (pf.scope === 1 ? 'nurse' : 'patient')
      store.setWindowSession({
        loggedIn: true,
        userId: pf.userId,
        username: pf.username || uname,
        roleCode,
        roleName: pf.roleName || '',
        displayName: pf.displayName || uname,
        staffId: pf.staffId || null,
        patientId: pf.patientId || null,
        largeFont: store.session.largeFont || false,
      })
      return { ok: true, mode: 'backend', roleCode, displayName: store.session.displayName }
    } catch (e) {
      // 如果是网络连不上（本地没开后端），降级离线演示；如果是后端明确返回业务错误（密码错/锁号/停用），直接报真实错误！
      if (e && !e.isNetworkError) {
        return { ok: false, msg: e.message || '后端登录校验失败' }
      }
      setSavedToken('')
    }
  }

  // 离线演示模式（GitHub Pages 或未启动本地后端）
  setSavedToken('')
  const res = store.login(uname, password)
  if (!res.ok) return res
  return { ok: true, mode: 'mock', roleCode: res.roleCode, displayName: store.session.displayName }
}

export async function performUnifiedLogout(store, router) {
  try {
    if (isLocalBackendEnv()) {
      await backendApi.logout()
    }
  } catch {}
  setSavedToken('')
  store.logout()
  if (router) router.push('/login')
}

export function homeRouteForRole(roleCode) {
  if (roleCode === 'admin') return '/admin/monitor'
  if (roleCode === 'nurse') return '/nurse/workbench'
  return '/patient/home'
}
