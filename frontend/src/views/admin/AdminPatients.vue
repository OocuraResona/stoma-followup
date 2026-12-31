<template>
  <div class="page-card">
    <div class="page-header-row">
      <div class="page-title-block">
        <h2>患者档案总览（基本信息 + 手术信息 + 家属信息） <el-tag size="small">课次 10-3 · IF-22 / IF-23</el-tag></h2>
        <p>科室负责人可检索本科室全部患者全生命周期档案，包含个人脱敏信息、紧急联系人/家属信息、手术出院与随访计划</p>
      </div>
      <div style="display:flex;gap:8px;align-items:center;">
        <el-input v-model="kw" size="small" placeholder="按姓名 / 档案号 / 住院号搜索" style="width:220px;" clearable />
        <el-button type="primary" size="small" @click="openCreate">新建患者档案</el-button>
      </div>
    </div>

    <el-table :data="filteredPatients" border stripe>
      <el-table-column prop="fileNo" label="档案号" width="110" />
      <el-table-column prop="hospitalNo" label="住院号" width="115" />
      <el-table-column prop="name" label="患者姓名" width="90" />
      <el-table-column label="性别 / 出生" width="130">
        <template #default="{ row }">{{ genderText(row.gender) }} · {{ row.birth || '—' }}</template>
      </el-table-column>
      <el-table-column label="本人电话" width="120">
        <template #default="{ row }">{{ row.phoneMasked || maskPhone(row.phone) }}</template>
      </el-table-column>
      <el-table-column label="家属信息（紧急联系人）" width="190">
        <template #default="{ row }">
          <div v-if="row.familyContact">{{ row.familyContact }}</div>
          <div style="font-size:12px;color:#5b7085;">{{ row.familyPhoneMasked || maskPhone(row.familyPhone) || '未登记电话' }}</div>
        </template>
      </el-table-column>
      <el-table-column label="最近手术 / 造口类型">
        <template #default="{ row }">
          <template v-if="latestSurgery(row.id)">
            <div>{{ latestSurgery(row.id).diagnosis }} · {{ latestSurgery(row.id).stomaType }}</div>
            <div style="font-size:12px;color:#5b7085;">出院日：{{ latestSurgery(row.id).dischargeDate }}</div>
          </template>
          <span v-else style="color:#99aabb;">尚未登记手术</span>
        </template>
      </el-table-column>
      <el-table-column label="主管医护" width="95">
        <template #default="{ row }">{{ primaryNurse(row.id) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="145">
        <template #default="{ row }">
          <el-button size="small" type="primary" link @click="openArchive(row)">完整档案</el-button>
          <el-button size="small" type="success" link @click="openEdit(row)">编辑家属</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 新建/编辑患者与家属信息 -->
    <el-dialog v-model="showForm" :title="editingId ? '编辑患者与家属信息' : '新建患者档案（IF-23）'" width="500px">
      <el-form :model="form" label-width="95px">
        <el-form-item label="患者姓名" required><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="住院号"><el-input v-model="form.hospitalNo" placeholder="如 ZY20261231" /></el-form-item>
        <el-form-item label="性别">
          <el-radio-group v-model="form.gender">
            <el-radio value="男">男</el-radio>
            <el-radio value="女">女</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="出生日期"><el-input v-model="form.birth" placeholder="YYYY-MM-DD" /></el-form-item>
        <el-form-item label="联系电话" required><el-input v-model="form.phone" placeholder="落库 AES-GCM 密文" /></el-form-item>
        <el-divider content-position="left">家属 / 紧急联系人信息</el-divider>
        <el-form-item label="家属及关系"><el-input v-model="form.familyContact" placeholder="如：王秀英（配偶）" /></el-form-item>
        <el-form-item label="家属电话"><el-input v-model="form.familyPhone" placeholder="紧急联系人手机号" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showForm = false">取消</el-button>
        <el-button type="primary" @click="savePatient">保存档案</el-button>
      </template>
    </el-dialog>

    <!-- 完整患者档案抽屉（基本 + 家属 + 手术 + 随访） -->
    <el-drawer v-model="showDrawer" :title="`患者完整档案 · ${activeArchive?.patient?.name || ''}`" size="56%">
      <template v-if="activeArchive">
        <el-descriptions title="一、患者基本与家属信息" :column="2" border size="small" style="margin-bottom:18px;">
          <el-descriptions-item label="档案号">{{ activeArchive.patient.fileNo }}</el-descriptions-item>
          <el-descriptions-item label="住院号">{{ activeArchive.patient.hospitalNo || '—' }}</el-descriptions-item>
          <el-descriptions-item label="姓名">{{ activeArchive.patient.name }}</el-descriptions-item>
          <el-descriptions-item label="性别 / 出生">{{ genderText(activeArchive.patient.gender) }} / {{ activeArchive.patient.birth || '—' }}</el-descriptions-item>
          <el-descriptions-item label="患者电话">{{ activeArchive.patient.phoneMasked || maskPhone(activeArchive.patient.phone) }}</el-descriptions-item>
          <el-descriptions-item label="主管医护">{{ activeArchive.primaryNurseName }}</el-descriptions-item>
          <el-descriptions-item label="紧急联系人 / 家属">{{ activeArchive.patient.familyContact || '未填写' }}</el-descriptions-item>
          <el-descriptions-item label="家属联系电话">{{ activeArchive.patient.familyPhoneMasked || maskPhone(activeArchive.patient.familyPhone) || '未填写' }}</el-descriptions-item>
        </el-descriptions>

        <h4 style="margin:0 0 8px;color:#153654;">二、手术与出院信息</h4>
        <el-table :data="activeArchive.surgeries" border size="small" style="margin-bottom:18px;">
          <el-table-column prop="diagnosis" label="病种诊断" width="120" />
          <el-table-column prop="stomaType" label="造口类型" width="145" />
          <el-table-column label="手术日期" width="115">
            <template #default="{ row }">{{ row.opDate || row.surgeryDate }}</template>
          </el-table-column>
          <el-table-column prop="dischargeDate" label="出院日期" width="115" />
          <el-table-column prop="note" label="手术说明" />
        </el-table>

        <h4 style="margin:0 0 8px;color:#153654;">三、周期随访计划（D0 / +7 / +30 / +90 / +180）</h4>
        <el-table :data="activeArchive.plans" border size="small">
          <el-table-column label="随访节点" width="150">
            <template #default="{ row }">{{ row.label || ('出院 +' + row.offsetDays + '天') }}</template>
          </el-table-column>
          <el-table-column prop="planDate" label="计划日期" width="115" />
          <el-table-column label="状态" width="90">
            <template #default="{ row }"><el-tag size="small">{{ planStateText(row.state) }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="adjustReason" label="调整说明" />
        </el-table>
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useAppStore, maskPhone } from '../../stores/appStore'
import { backendApi, syncIfConnected } from '../../api/client'

const store = useAppStore()
const kw = ref('')
const showForm = ref(false)
const editingId = ref(null)
const form = reactive({ name: '', hospitalNo: '', gender: '男', birth: '1968-01-01', phone: '', familyContact: '', familyPhone: '' })
const showDrawer = ref(false)
const activeArchive = ref(null)

const filteredPatients = computed(() => {
  const q = kw.value.trim().toLowerCase()
  if (!q) return store.patients
  return store.patients.filter(p =>
    (p.name || '').toLowerCase().includes(q) ||
    (p.fileNo || '').toLowerCase().includes(q) ||
    (p.hospitalNo || '').toLowerCase().includes(q)
  )
})

onMounted(async () => {
  try {
    const r = await syncIfConnected(() => backendApi.listPatients())
    if (r.synced && Array.isArray(r.data)) {
      const oldMap = new Map(store.patients.map(p => [p.id, p]))
      store.patients = r.data.map(p => {
        const prev = oldMap.get(p.id)
        return {
          ...p,
          phone: prev?.phone && !prev.phone.includes('*') ? prev.phone : p.phoneMasked,
          familyPhone: prev?.familyPhone && !prev.familyPhone.includes('*') ? prev.familyPhone : p.familyPhoneMasked,
        }
      })
    }
  } catch {}
})

function genderText(g) {
  if (g === 1 || g === '男') return '男'
  if (g === 2 || g === '女') return '女'
  return '未知'
}

function planStateText(st) {
  if (typeof st === 'string') return st
  return ({ 0: '待访', 1: '到期', 2: '已访', 3: '逾期', 4: '暂停' })[st] || '待访'
}

function latestSurgery(pid) {
  return store.surgeries.find(s => s.patientId === pid) || null
}

function primaryNurse(pid) {
  const b = store.getActiveBinding(pid)
  return b ? store.getStaffName(b.staffId) : '未绑定'
}

function openCreate() {
  editingId.value = null
  Object.assign(form, { name: '', hospitalNo: '', gender: '男', birth: '1968-06-15', phone: '', familyContact: '', familyPhone: '' })
  showForm.value = true
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    name: row.name,
    hospitalNo: row.hospitalNo || '',
    gender: genderText(row.gender),
    birth: row.birth || '',
    phone: '',
    familyContact: row.familyContact || '',
    familyPhone: '',
  })
  showForm.value = true
}

async function savePatient() {
  if (!form.name.trim()) { ElMessage.warning('请填写患者姓名'); return }
  const genderNum = form.gender === '男' ? 1 : 2
  try {
    if (editingId.value) {
      const payload = {
        name: form.name.trim(),
        hospitalNo: form.hospitalNo.trim(),
        gender: genderNum,
        birth: form.birth || null,
        familyContact: form.familyContact.trim(),
        ...(form.phone.trim() ? { phone: form.phone.trim() } : {}),
        ...(form.familyPhone.trim() ? { familyPhone: form.familyPhone.trim() } : {}),
      }
      const r = await syncIfConnected(() => backendApi.updatePatient(editingId.value, payload))
      const target = store.patients.find(p => p.id === editingId.value)
      if (target) {
        Object.assign(target, r.synced ? r.data : {
          name: form.name.trim(), hospitalNo: form.hospitalNo.trim(), gender: form.gender, birth: form.birth,
          familyContact: form.familyContact.trim(),
          ...(form.phone.trim() ? { phone: form.phone.trim() } : {}),
          ...(form.familyPhone.trim() ? { familyPhone: form.familyPhone.trim() } : {}),
        })
      }
      store.logAudit('更新患者与家属档案', form.name.trim())
      ElMessage.success('患者与家属信息已更新')
    } else {
      if (!form.phone.trim()) { ElMessage.warning('新建档案需填写联系电话'); return }
      const r = await syncIfConnected(() => backendApi.createPatient({
        name: form.name.trim(), hospitalNo: form.hospitalNo.trim(), gender: genderNum,
        birth: form.birth || null, phone: form.phone.trim(),
        familyContact: form.familyContact.trim(), familyPhone: form.familyPhone.trim(),
      }))
      if (r.synced) store.patients.unshift(r.data)
      else store.createPatient({ ...form })
      ElMessage.success('患者档案已创建')
    }
    showForm.value = false
  } catch (e) { ElMessage.error(e.message) }
}

async function openArchive(row) {
  try {
    const r = await syncIfConnected(() => backendApi.getPatientArchive(row.id))
    if (r.synced) {
      activeArchive.value = r.data
      showDrawer.value = true
      return
    }
  } catch {}
  activeArchive.value = {
    patient: row,
    primaryNurseName: primaryNurse(row.id),
    surgeries: store.surgeries.filter(s => s.patientId === row.id),
    plans: store.plans.filter(p => p.patientId === row.id),
  }
  showDrawer.value = true
}
</script>
