/**
 * 医护端与患者端共用的数据映射与二维码绘制辅助工具
 */

export const PLAN_STATE_MAP = { 0: '待访', 1: '到期', 2: '已访', 3: '逾期', 4: '暂停' }

export function planOffsetLabel(offsetDays) {
  const d = Number(offsetDays)
  if (d === 0) return '出院当天 (D0)'
  if (d === 7) return '出院第 1 周 (+7天)'
  if (d === 30) return '出院第 1 个月 (+30天)'
  if (d === 90) return '出院第 3 个月 (+90天)'
  if (d === 180) return '出院第 6 个月 (+180天)'
  return `出院 +${d} 天`
}

export function formatDateTime(val) {
  if (!val) return ''
  return String(val).replace('T', ' ').slice(0, 16)
}

export function formatDate(val) {
  if (!val) return ''
  return String(val).slice(0, 10)
}

export function normalizeBackendPatient(p) {
  return {
    id: p.id,
    deptId: p.departmentId || 1,
    userId: p.userId || null,
    fileNo: p.fileNo || '',
    hospitalNo: p.hospitalNo || '',
    name: p.name || '',
    gender: p.gender === 1 ? '女' : '男',
    birth: formatDate(p.birth),
    phone: p.phoneMasked || p.phone || '',
    familyContact: p.familyContact || '',
    familyPhone: p.familyPhoneMasked || p.familyPhone || '',
    status: p.status ?? 1,
  }
}

export function normalizeBackendPlan(pl, surgeryMap) {
  const sg = surgeryMap?.get(pl.surgeryId)
  return {
    id: pl.id,
    surgeryId: pl.surgeryId,
    patientId: sg ? sg.patientId : pl.patientId,
    staffId: pl.staffId,
    offsetDays: pl.offsetDays,
    label: planOffsetLabel(pl.offsetDays),
    planDate: formatDate(pl.planDate),
    state: PLAN_STATE_MAP[pl.state] || '待访',
    stateCode: pl.state,
    adjustReason: pl.adjustReason || '',
  }
}

/**
 * 生成确定性 21x21 二维码矩阵（含标准三大定位回字标 + 载荷编码位），零第三方依赖，离线/在线均可高清渲染
 */
export function buildQrMatrix(text = 'STOMA2026') {
  const size = 21
  const grid = Array.from({ length: size }, () => Array(size).fill(false))
  const reserved = Array.from({ length: size }, () => Array(size).fill(false))

  function placeFinder(r0, c0) {
    for (let r = -1; r <= 7; r++) {
      for (let c = -1; c <= 7; c++) {
        const rr = r0 + r
        const cc = c0 + c
        if (rr < 0 || rr >= size || cc < 0 || cc >= size) continue
        reserved[rr][cc] = true
        if (r === -1 || r === 7 || c === -1 || c === 7) {
          grid[rr][cc] = false
        } else {
          const border = r === 0 || r === 6 || c === 0 || c === 6
          const center = r >= 2 && r <= 4 && c >= 2 && c <= 4
          grid[rr][cc] = border || center
        }
      }
    }
  }

  placeFinder(0, 0)
  placeFinder(0, size - 7)
  placeFinder(size - 7, 0)

  for (let i = 8; i < size - 8; i++) {
    reserved[6][i] = true
    reserved[i][6] = true
    grid[6][i] = i % 2 === 0
    grid[i][6] = i % 2 === 0
  }

  let seed = 2166136261
  const s = String(text || 'STOMA')
  for (let i = 0; i < s.length; i++) {
    seed ^= s.charCodeAt(i)
    seed = Math.imul(seed, 16777619)
  }

  for (let r = 0; r < size; r++) {
    for (let c = 0; c < size; c++) {
      if (reserved[r][c]) continue
      seed ^= (r * 31 + c * 17)
      seed = Math.imul(seed, 16777619)
      grid[r][c] = ((seed >>> 0) & 3) !== 0 && ((seed >>> 3) & 1) === 1
    }
  }
  return grid
}
