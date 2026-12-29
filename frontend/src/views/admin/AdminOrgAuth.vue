<template>
  <div>
    <!-- P-24 科室管理（单院部署起点，无医院实体） -->
    <div v-if="tab === 'dept'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>科室管理 <el-tag size="small">P-24 · IF-44 / IF-45</el-tag></h2>
          <p>经评审确认面向重医附一院单院部署，取消多院层级，组织起点下沉至科室，名称全局唯一（UQ: name）</p>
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

    <!-- P-25 医护管理 -->
    <div v-else-if="tab === 'staff'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>医护人员管理 <el-tag size="small">P-25 · IF-46 / IF-47</el-tag></h2>
          <p>每名医护具有唯一工号（staff_no UQ）并一对一关联医护账号；离岗停用前检查未结任务</p>
        </div>
        <el-button type="primary" size="small" @click="showStaff = true">新增医护人员</el-button>
      </div>
      <el-table :data="store.staff" border stripe>
        <el-table-column prop="staffNo" label="唯一工号" width="110" />
        <el-table-column prop="name" label="姓名" width="100" />
        <el-table-column prop="title" label="职称 / 岗位" />
        <el-table-column label="所属科室" width="170">
          <template #default="{ row }">{{ store.departments.find(d => d.id === row.deptId)?.name }}</template>
        </el-table-column>
        <el-table-column label="电话（脱敏）" width="130">
          <template #default="{ row }">{{ maskPhone(row.phone) }}</template>
        </el-table-column>
        <el-table-column label="在岗状态" width="100">
          <template #default="{ row }"><el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '在岗' : '停用' }}</el-tag></template>
        </el-table-column>
      </el-table>
      <el-dialog v-model="showStaff" title="新增医护档案（IF-47）" width="440px">
        <el-form :model="staffForm" label-width="85px">
          <el-form-item label="唯一工号" required><el-input v-model="staffForm.staffNo" placeholder="如 CY1004" /></el-form-item>
          <el-form-item label="姓名" required><el-input v-model="staffForm.name" /></el-form-item>
          <el-form-item label="职称"><el-input v-model="staffForm.title" /></el-form-item>
          <el-form-item label="手机号"><el-input v-model="staffForm.phone" /></el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showStaff = false">取消</el-button>
          <el-button type="primary" @click="saveStaff">保存</el-button>
        </template>
      </el-dialog>
    </div>

    <!-- P-26 用户管理 -->
    <div v-else-if="tab === 'users'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>账号管理（统一表 t_user） <el-tag size="small">P-26 · IF-48 / IF-49 / IF-50</el-tag></h2>
          <p>概念层区分管理员账号、医护账号与患者账号，逻辑表归并至 t_user（以 role_id 区分）；停用/重置密码立即失效会话</p>
        </div>
      </div>
      <el-table :data="store.users" border stripe>
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="username" label="登录名" width="140" />
        <el-table-column prop="displayName" label="显示姓名" />
        <el-table-column label="账号分类（角色）" width="180">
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
            <el-button size="small" link type="warning" @click="toggleUser(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
            <el-button size="small" link type="primary" @click="resetPwd(row)">重置密码(IF-50)</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- P-27 角色与授权（含限时专项患者访问授权 t_patient_grant IF-78！） -->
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
                <el-button size="small" link type="warning" @click="row.status = row.status === 1 ? 0 : 1; store.persist()">切换</el-button>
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
import { ref, reactive } from 'vue'
import { ElMessage } from 'element-plus'
import { useAppStore, maskPhone } from '../../stores/appStore'

defineProps({ tab: { type: String, default: 'dept' } })
const store = useAppStore()

const showDept = ref(false)
const deptForm = reactive({ name: '', phone: '023-89012299' })
const showStaff = ref(false)
const staffForm = reactive({ staffNo: 'CY1004', name: '', title: '护师', phone: '13883001004' })
const showGrant = ref(false)
const grantForm = reactive({ patientId: 2, staffId: 3, expiresAt: '2027-01-15 18:00', reason: '' })
const newMethod = ref('')

function saveDept() {
  if (!deptForm.name.trim()) { ElMessage.warning('请填写科室名称'); return }
  if (store.departments.some(d => d.name === deptForm.name.trim())) { ElMessage.error('单院科室名称不可重复'); return }
  store.departments.push({ id: Date.now(), name: deptForm.name.trim(), phone: deptForm.phone, status: 1 })
  store.logAudit('新增科室', deptForm.name.trim())
  ElMessage.success('科室已保存')
  showDept.value = false
  deptForm.name = ''
}
function toggleDept(row) {
  row.status = row.status === 1 ? 0 : 1
  store.logAudit('切换科室状态', `${row.name} -> ${row.status === 1 ? '启用' : '停用'}`)
}
function saveStaff() {
  if (!staffForm.staffNo || !staffForm.name) { ElMessage.warning('工号与姓名必填'); return }
  if (store.staff.some(s => s.staffNo === staffForm.staffNo)) { ElMessage.error('工号重复，禁止保存'); return }
  const id = Math.max(0, ...store.staff.map(s => s.id)) + 1
  store.staff.push({ id, userId: null, deptId: 1, ...staffForm, status: 1 })
  store.logAudit('新增医护档案', `${staffForm.staffNo} ${staffForm.name}`)
  ElMessage.success('医护档案已保存')
  showStaff.value = false
}
function toggleUser(row) {
  row.status = row.status === 1 ? 0 : 1
  store.logAudit('变更账号状态', `${row.username} -> ${row.status === 1 ? '启用' : '停用（已注销会话）'}`)
  ElMessage.success('账号状态已更新')
}
function resetPwd(row) {
  row.password = '123456'
  store.logAudit('重置用户密码', `${row.username}（已强制下线原会话）`)
  ElMessage.success(`已重置 ${row.username} 密码为 123456`)
}
function saveGrant() {
  if (!grantForm.reason.trim()) { ElMessage.warning('请填写专项授权原因'); return }
  store.grants.unshift({ id: Date.now(), ...grantForm, grantorId: 1, status: 1, createdAt: '2026-12-29 11:05' })
  store.logAudit('签发限时专项授权', `患者#${grantForm.patientId} -> ${store.getStaffName(grantForm.staffId)}`)
  ElMessage.success('专项授权已生效（切换该医护账号可立即查看该患者）')
  showGrant.value = false
  grantForm.reason = ''
}
function revokeGrant(row) {
  row.status = 0
  store.logAudit('撤回限时专项授权', `患者#${row.patientId} -> ${store.getStaffName(row.staffId)}`)
  ElMessage.warning('已撤回专项访问权，原医护再次请求即刻受限')
}
function addMethod() {
  if (!newMethod.value.trim()) return
  store.methods.push({ id: Date.now(), name: newMethod.value.trim(), status: 1 })
  store.logAudit('新增随访方式字典', newMethod.value.trim())
  newMethod.value = ''
  ElMessage.success('已添加随访方式')
}
</script>
