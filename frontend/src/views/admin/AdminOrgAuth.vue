<template>
  <div>
    <!-- P-24 科室管理（单院部署起点，无医院实体） -->
    <div v-if="tab === 'dept'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>科室管理 <el-tag size="small">P-24 · IF-44 / IF-45</el-tag></h2>
          <p>面向重医附一院单院单科室部署，组织起点为科室，科室名称全局唯一（UQ: name）</p>
        </div>
        <el-button type="primary" size="small" @click="showDept = true">新增科室</el-button>
      </div>
      <el-table :data="store.departments" border stripe>
        <el-table-column prop="id" label="编号" width="75" />
        <el-table-column prop="name" label="科室名称（全局唯一）" />
        <el-table-column prop="phone" label="联系电话" width="160" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag></template>
        </el-table-column>
        <el-table-column label="操作" width="120">
          <template #default="{ row }">
            <el-button size="small" link type="warning" @click="toggleDept(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-dialog v-model="showDept" title="新增科室（IF-45）" width="420px">
        <el-form :model="deptForm" label-width="85px">
          <el-form-item label="科室名称" required><el-input v-model="deptForm.name" /></el-form-item>
          <el-form-item label="联系电话"><el-input v-model="deptForm.phone" /></el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showDept = false">取消</el-button>
          <el-button type="primary" @click="saveDept">保存</el-button>
        </template>
      </el-dialog>
    </div>

    <!-- P-25 医护人员管理与个人二维码生成（课次 10-2） -->
    <div v-else-if="tab === 'staff'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>医护人员管理与个人二维码 <el-tag size="small">P-25 · IF-46 / IF-47</el-tag></h2>
          <p>唯一工号建档并自动联建医护账号（默认密码 123456）；支持生成每名医护专属绑定二维码供患者扫码</p>
        </div>
        <el-button type="primary" size="small" @click="showStaff = true">新增医护人员（自动建号）</el-button>
      </div>
      <el-table :data="store.staff" border stripe>
        <el-table-column prop="staffNo" label="唯一工号" width="105" />
        <el-table-column prop="name" label="姓名" width="95" />
        <el-table-column prop="title" label="职称 / 岗位" />
        <el-table-column label="关联账号" width="130">
          <template #default="{ row }">{{ staffUsername(row) }}</template>
        </el-table-column>
        <el-table-column label="所属科室" width="160">
          <template #default="{ row }">{{ store.departments.find(d => d.id === row.deptId)?.name || '肠外科' }}</template>
        </el-table-column>
        <el-table-column label="电话（脱敏）" width="125">
          <template #default="{ row }">{{ row.phoneMasked || maskPhone(row.phone) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="85">
          <template #default="{ row }"><el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '在岗' : '停用' }}</el-tag></template>
        </el-table-column>
        <el-table-column label="操作" width="180">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="openStaffQr(row)">个人二维码</el-button>
            <el-button size="small" type="warning" link @click="toggleStaff(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-dialog v-model="showStaff" title="新增医护人员（同步创建关联医护账号）" width="460px">
        <el-form :model="staffForm" label-width="90px">
          <el-form-item label="唯一工号" required><el-input v-model="staffForm.staffNo" placeholder="如 CY1004" /></el-form-item>
          <el-form-item label="姓名" required><el-input v-model="staffForm.name" placeholder="如 李梅" /></el-form-item>
          <el-form-item label="登录账号"><el-input v-model="staffForm.username" placeholder="留空自动生成 nurse_工号" /></el-form-item>
          <el-form-item label="职称"><el-input v-model="staffForm.title" /></el-form-item>
          <el-form-item label="手机号"><el-input v-model="staffForm.phone" /></el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showStaff = false">取消</el-button>
          <el-button type="primary" @click="saveStaff">保存并开通账号</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="showQr" :title="`医护个人专属绑定二维码 · ${qrStaff?.name || ''}`" width="400px">
        <div v-if="qrStaff" style="text-align:center;padding:8px 0;">
          <div style="font-size:15px;font-weight:700;color:#153654;margin-bottom:4px;">
            {{ qrStaff.name }} · {{ qrStaff.title }}
          </div>
          <div style="font-size:12px;color:#5b7085;margin-bottom:14px;">
            工号：{{ qrStaff.staffNo }} ｜ 科室：重医附一院肠外科
          </div>
          <div style="display:inline-block;padding:12px;border:1px solid #d7e3ee;border-radius:12px;background:#fff;">
            <img v-if="qrDataUrl" :src="qrDataUrl" alt="医护个人二维码" style="width:210px;height:210px;display:block;" />
          </div>
          <div style="font-size:12px;color:#087b76;margin-top:12px;word-break:break-all;">
            扫码入口：{{ qrPayload }}
          </div>
          <p style="font-size:12px;color:#6c7f93;margin:8px 0 0;">
            出院患者微信扫码进入 P-02 页面，核验身份与家属信息即可完成绑定激活
          </p>
        </div>
        <template #footer>
          <el-button @click="showQr = false">关闭</el-button>
          <el-button type="primary" @click="downloadQr">下载二维码 PNG</el-button>
        </template>
      </el-dialog>
    </div>

    <!-- P-26 用户管理（课次 10-1） -->
    <div v-else-if="tab === 'users'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>账号管理（统一表 t_user） <el-tag size="small">P-26 · IF-48 / IF-49 / IF-50</el-tag></h2>
          <p>概念层区分管理员账号、医护账号与患者账号，逻辑表归并至 t_user；停用/重置密码立即失效会话</p>
        </div>
        <el-input v-model="userKw" size="small" placeholder="搜索登录名或姓名" style="width:210px;" clearable />
      </div>
      <el-table :data="filteredUsers" border stripe>
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="username" label="登录名" width="140" />
        <el-table-column prop="displayName" label="显示姓名" />
        <el-table-column label="账号分类（角色）" width="150">
          <template #default="{ row }">
            <el-tag :type="row.roleCode === 'admin' ? 'danger' : row.roleCode === 'nurse' ? 'primary' : 'success'">
              {{ row.roleCode === 'admin' ? '管理员账号' : row.roleCode === 'nurse' ? '医护账号' : '患者账号' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }"><el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag></template>
        </el-table-column>
        <el-table-column label="操作" width="210">
          <template #default="{ row }">
            <template v-if="row.username === store.session.username">
              <el-tag size="small" type="info">当前登录账号</el-tag>
            </template>
            <template v-else>
              <el-button size="small" link type="warning" @click="toggleUser(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
              <el-button size="small" link type="primary" @click="resetPwd(row)">重置密码(IF-50)</el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- P-27 角色与授权（含限时专项患者访问授权 t_patient_grant IF-78） -->
    <div v-else-if="tab === 'roles'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>角色与限时专项授权 <el-tag size="small">P-27 · IF-51 / IF-52 / IF-53 / IF-78</el-tag></h2>
          <p>维护 RBAC 角色菜单与数据范围，并支持向同科非负责医护签发限时专项访问权（t_patient_grant）</p>
        </div>
        <el-button type="success" size="small" @click="showGrant = true">签发同科医护限时专项授权（IF-78）</el-button>
      </div>

      <el-table :data="store.roles" border size="small" style="margin-bottom:18px;">
        <el-table-column prop="name" label="角色名" width="200" />
        <el-table-column prop="scope" label="数据访问范围" width="210" />
        <el-table-column label="已授权页面数" width="120">
          <template #default="{ row }">{{ row.menus.length }} 页</template>
        </el-table-column>
        <el-table-column label="权限版本" width="90"><template #default="{ row }">v{{ row.version }}</template></el-table-column>
        <el-table-column label="菜单编码">
          <template #default="{ row }"><span style="font-size:12px;color:#4a6075;">{{ row.menus.join(', ') }}</span></template>
        </el-table-column>
      </el-table>

      <el-divider>限时专项患者访问授权记录（t_patient_grant · 呼应 NFR-SEC-01）</el-divider>
      <el-table :data="store.grants" border size="small">
        <el-table-column label="目标患者" width="150">
          <template #default="{ row }">{{ store.getPatientById(row.patientId)?.fileNo }} · {{ store.getPatientById(row.patientId)?.name }}</template>
        </el-table-column>
        <el-table-column label="获授权医护" width="120">
          <template #default="{ row }">{{ store.getStaffName(row.staffId) }}</template>
        </el-table-column>
        <el-table-column prop="expiresAt" label="失效时间" width="155" />
        <el-table-column prop="reason" label="专项授权原因" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }"><el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '有效' : '已撤回' }}</el-tag></template>
        </el-table-column>
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <el-button v-if="row.status === 1" size="small" type="danger" link @click="revokeGrant(row)">立即撤回</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-dialog v-model="showGrant" title="授予同科非负责医护限时专项访问权（IF-78）" width="460px">
        <el-form :model="grantForm" label-width="100px">
          <el-form-item label="目标患者">
            <el-select v-model="grantForm.patientId" style="width:100%;">
              <el-option v-for="p in store.patients" :key="p.id" :label="`${p.fileNo} · ${p.name}`" :value="p.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="获授权医护">
            <el-select v-model="grantForm.staffId" style="width:100%;">
              <el-option v-for="s in store.staff.filter(x => x.id !== 1)" :key="s.id" :label="`${s.name}（${s.title}）`" :value="s.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="失效时间"><el-input v-model="grantForm.expiresAt" /></el-form-item>
          <el-form-item label="授权原因" required><el-input v-model="grantForm.reason" placeholder="如：会诊 / 休假代班查看随访记录" /></el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showGrant = false">取消</el-button>
          <el-button type="primary" @click="saveGrant">确认签发</el-button>
        </template>
      </el-dialog>
    </div>

    <!-- P-28 字典与操作日志 -->
    <div v-else class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>随访方式字典与操作审计日志 <el-tag size="small">P-28 · IF-33 / IF-54 / IF-55</el-tag></h2>
          <p>维护随访方式字典（停用后历史可读）；关键操作全量记入 t_audit 保留至少 1 年</p>
        </div>
      </div>

      <el-row :gutter="18">
        <el-col :span="9">
          <h4 style="margin:0 0 8px;color:#173a5e;">随访方式字典（t_method）</h4>
          <div style="display:flex;gap:8px;margin-bottom:10px;">
            <el-input v-model="newMethod" size="small" placeholder="新增随访方式，如：造口门诊复诊" />
            <el-button size="small" type="primary" @click="addMethod">新增</el-button>
          </div>
          <el-table :data="store.methods" border size="small">
            <el-table-column prop="name" label="方式名称" />
            <el-table-column label="状态" width="80">
              <template #default="{ row }"><el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag></template>
            </el-table-column>
            <el-table-column label="操作" width="75">
              <template #default="{ row }">
                <el-button size="small" link type="warning" @click="toggleMethod(row)">切换</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-col>
        <el-col :span="15">
          <h4 style="margin:0 0 8px;color:#173a5e;">实时操作审计日志（t_audit）</h4>
          <el-table :data="store.audits" border size="small" max-height="420">
            <el-table-column prop="time" label="时间" width="145" />
            <el-table-column prop="actor" label="操作人" width="170" />
            <el-table-column prop="action" label="动作" width="150" />
            <el-table-column prop="target" label="对象与详情" />
          </el-table>
        </el-col>
      </el-row>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch } from 'vue'
import { ElMessage } from 'element-plus'
import QRCode from 'qrcode'
import { useAppStore, maskPhone } from '../../stores/appStore'
import { backendApi, syncIfConnected, toIsoDateTime, safeParseJson } from '../../api/client'

const props = defineProps({ tab: { type: String, default: 'dept' } })
const store = useAppStore()

const showDept = ref(false)
const deptForm = reactive({ name: '', phone: '023-89012299' })
const showStaff = ref(false)
const staffForm = reactive({ staffNo: 'CY1004', name: '', username: '', title: '护师', phone: '13883001004' })
const showQr = ref(false)
const qrStaff = ref(null)
const qrDataUrl = ref('')
const qrPayload = ref('')
const userKw = ref('')
const showGrant = ref(false)
const grantForm = reactive({ patientId: 2, staffId: 3, expiresAt: '2027-01-15 18:00', reason: '' })
const newMethod = ref('')

const filteredUsers = computed(() => {
  const kw = userKw.value.trim().toLowerCase()
  if (!kw) return store.users
  return store.users.filter(u => u.username.toLowerCase().includes(kw) || (u.displayName || '').toLowerCase().includes(kw))
})

function staffUsername(row) {
  if (row.username) return row.username
  return store.users.find(u => u.id === row.userId)?.username || `nurse_${row.staffNo.toLowerCase()}`
}

async function loadTab(tabName) {
  try {
    if (tabName === 'dept') {
      const r = await syncIfConnected(() => backendApi.listDepartments())
      if (r.synced && Array.isArray(r.data)) store.departments = r.data
    } else if (tabName === 'staff') {
      const r = await syncIfConnected(() => backendApi.listStaff())
      if (r.synced && Array.isArray(r.data)) {
        store.staff = r.data.map(s => ({ ...s, deptId: s.departmentId, phone: s.phoneMasked }))
      }
    } else if (tabName === 'users') {
      const r = await syncIfConnected(() => backendApi.listUsers())
      if (r.synced && Array.isArray(r.data)) store.users = r.data
    } else if (tabName === 'roles') {
      const [rRoles, rGrants] = await Promise.all([
        syncIfConnected(() => backendApi.listRoles()),
        syncIfConnected(() => backendApi.listAuthorizations()),
      ])
      if (rRoles.synced && Array.isArray(rRoles.data)) {
        const scopeLabel = { 0: '仅本人记录', 1: '本人主管患者 + 专项授权', 2: '本科室全局' }
        store.roles = rRoles.data.map(r => ({
          ...r,
          scope: scopeLabel[r.scope] || String(r.scope),
          menus: safeParseJson(r.menus, []),
        }))
      }
      if (rGrants.synced && Array.isArray(rGrants.data)) {
        store.grants = rGrants.data.map(g => ({
          ...g,
          expiresAt: String(g.expiresAt || '').replace('T', ' ').slice(0, 16),
        }))
      }
    } else if (tabName === 'dict') {
      const [rMethods, rAudits] = await Promise.all([
        syncIfConnected(() => backendApi.listMethods()),
        syncIfConnected(() => backendApi.listAudits()),
      ])
      if (rMethods.synced && Array.isArray(rMethods.data)) store.methods = rMethods.data
      if (rAudits.synced && Array.isArray(rAudits.data)) {
        store.audits = rAudits.data.map(a => {
          const det = safeParseJson(a.detail, null)
          const summary = det && typeof det === 'object' ? (det.summary || JSON.stringify(det)) : String(a.detail || '')
          const u = store.users.find(x => x.id === a.userId)
          return {
            id: a.id,
            time: String(a.createdAt || '').replace('T', ' ').slice(0, 16),
            actor: u ? `${u.displayName}（${u.username}）` : `用户#${a.userId}`,
            action: a.event,
            target: `${a.objectRef} · ${summary}`,
          }
        })
      }
    }
  } catch {}
}

watch(() => props.tab, (t) => loadTab(t), { immediate: true })

async function openStaffQr(row) {
  qrStaff.value = row
  const base = `${window.location.origin}${window.location.pathname}#/scan-bind`
  qrPayload.value = `${base}?staffNo=${encodeURIComponent(row.staffNo)}&staffName=${encodeURIComponent(row.name)}`
  try {
    qrDataUrl.value = await QRCode.toDataURL(qrPayload.value, { width: 220, margin: 1, color: { dark: '#153654', light: '#ffffff' } })
  } catch {
    qrDataUrl.value = ''
  }
  showQr.value = true
  store.logAudit('生成医护个人二维码', `${row.staffNo} ${row.name}`)
}

function downloadQr() {
  if (!qrDataUrl.value || !qrStaff.value) return
  const a = document.createElement('a')
  a.href = qrDataUrl.value
  a.download = `医护绑定二维码_${qrStaff.value.staffNo}_${qrStaff.value.name}.png`
  a.click()
}

async function saveDept() {
  if (!deptForm.name.trim()) { ElMessage.warning('请填写科室名称'); return }
  try {
    const r = await syncIfConnected(() => backendApi.createDepartment({ name: deptForm.name.trim(), phone: deptForm.phone }))
    if (r.synced) {
      store.departments.push(r.data)
    } else {
      if (store.departments.some(d => d.name === deptForm.name.trim())) { ElMessage.error('单院科室名称不可重复'); return }
      store.departments.push({ id: Date.now(), name: deptForm.name.trim(), phone: deptForm.phone, status: 1 })
    }
    store.logAudit('新增科室', deptForm.name.trim())
    ElMessage.success('科室已保存')
    showDept.value = false
    deptForm.name = ''
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function toggleDept(row) {
  const next = row.status === 1 ? 0 : 1
  try {
    await syncIfConnected(() => backendApi.updateDepartmentStatus(row.id, next))
    row.status = next
    store.logAudit('切换科室状态', `${row.name} -> ${next === 1 ? '启用' : '停用'}`)
  } catch (e) { ElMessage.error(e.message) }
}

async function saveStaff() {
  if (!staffForm.staffNo || !staffForm.name) { ElMessage.warning('工号与姓名必填'); return }
  try {
    const r = await syncIfConnected(() => backendApi.createStaff({ ...staffForm }))
    if (r.synced) {
      store.staff.push({ ...r.data, deptId: 1, phone: r.data.phoneMasked })
      ElMessage.success(`医护档案已落库，关联登录账号：${r.data.username}（初始密码 123456）`)
    } else {
      if (store.staff.some(s => s.staffNo === staffForm.staffNo)) { ElMessage.error('工号重复，禁止保存'); return }
      const id = Math.max(0, ...store.staff.map(s => s.id)) + 1
      const uname = staffForm.username.trim() || `nurse_${staffForm.staffNo.toLowerCase()}`
      const uid = Math.max(0, ...store.users.map(u => u.id)) + 1
      store.users.push({ id: uid, deptId: 1, roleId: 2, roleCode: 'nurse', username: uname, password: '123456', displayName: `${staffForm.name}（${staffForm.title}）`, status: 1, staffId: id, patientId: null })
      store.staff.push({ id, userId: uid, username: uname, deptId: 1, staffNo: staffForm.staffNo, name: staffForm.name, title: staffForm.title, phone: staffForm.phone, status: 1 })
      ElMessage.success(`医护档案已保存，自动开通账号：${uname}（初始密码 123456）`)
    }
    store.logAudit('新增医护与账号', `${staffForm.staffNo} ${staffForm.name}`)
    showStaff.value = false
    Object.assign(staffForm, { staffNo: `CY100${store.staff.length + 1}`, name: '', username: '', title: '护师', phone: '13883001009' })
  } catch (e) { ElMessage.error(e.message) }
}

async function toggleStaff(row) {
  const next = row.status === 1 ? 0 : 1
  try {
    await syncIfConnected(() => backendApi.updateStaffStatus(row.id, next))
    row.status = next
    store.logAudit('切换医护在岗状态', `${row.name} -> ${next === 1 ? '在岗' : '停用'}`)
  } catch (e) { ElMessage.error(e.message) }
}

async function toggleUser(row) {
  const next = row.status === 1 ? 0 : 1
  try {
    await syncIfConnected(() => backendApi.updateUserStatus(row.id, next))
    row.status = next
    store.logAudit('变更账号状态', `${row.username} -> ${next === 1 ? '启用' : '停用（已注销会话）'}`)
    ElMessage.success('账号状态已更新')
  } catch (e) { ElMessage.error(e.message) }
}

async function resetPwd(row) {
  try {
    await syncIfConnected(() => backendApi.resetUserPassword(row.id))
    row.password = '123456'
    store.logAudit('重置用户密码', `${row.username}（已强制下线原会话）`)
    ElMessage.success(`已重置 ${row.username} 密码为 123456`)
  } catch (e) { ElMessage.error(e.message) }
}

async function saveGrant() {
  if (!grantForm.reason.trim()) { ElMessage.warning('请填写专项授权原因'); return }
  try {
    const r = await syncIfConnected(() => backendApi.grantAuthorization({
      patientId: grantForm.patientId, staffId: grantForm.staffId,
      expiresAt: toIsoDateTime(grantForm.expiresAt), reason: grantForm.reason.trim()
    }))
    store.grants.unshift({
      id: r.synced ? r.data.id : Date.now(),
      ...grantForm, grantorId: 1, status: 1, createdAt: '2026-12-31 09:30'
    })
    store.logAudit('签发限时专项授权', `患者#${grantForm.patientId} -> ${store.getStaffName(grantForm.staffId)}`)
    ElMessage.success('专项授权已生效')
    showGrant.value = false
    grantForm.reason = ''
  } catch (e) { ElMessage.error(e.message) }
}

async function revokeGrant(row) {
  try {
    await syncIfConnected(() => backendApi.revokeAuthorization(row.id))
    row.status = 0
    store.logAudit('撤回限时专项授权', `患者#${row.patientId} -> ${store.getStaffName(row.staffId)}`)
    ElMessage.warning('已撤回专项访问权')
  } catch (e) { ElMessage.error(e.message) }
}

async function addMethod() {
  if (!newMethod.value.trim()) return
  try {
    const r = await syncIfConnected(() => backendApi.createMethod(newMethod.value.trim()))
    store.methods.push(r.synced ? r.data : { id: Date.now(), name: newMethod.value.trim(), status: 1 })
    store.logAudit('新增随访方式字典', newMethod.value.trim())
    newMethod.value = ''
    ElMessage.success('已添加随访方式')
  } catch (e) { ElMessage.error(e.message) }
}

async function toggleMethod(row) {
  const next = row.status === 1 ? 0 : 1
  try {
    await syncIfConnected(() => backendApi.updateMethodStatus(row.id, next))
    row.status = next
    store.persist()
  } catch (e) { ElMessage.error(e.message) }
}
</script>
