<template>
  <div>
    <!-- P-12 患者列表 -->
    <div v-if="mode === 'list'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>患者列表 <el-tag size="small">P-12 · IF-22 / IF-23</el-tag></h2>
          <p>仅展示本人主管、本人建档（发码阶段）及科室负责人签发限时专项授权的患者档案</p>
        </div>
        <div style="display:flex;gap:8px;">
          <el-input v-model="kw" placeholder="按姓名或档案号搜索" size="small" style="width:200px;" clearable @keyup.enter="loadPatients" />
          <el-button size="small" plain @click="loadPatients">查询</el-button>
          <el-button type="primary" size="small" @click="showCreate = true">新建患者档案（IF-23）</el-button>
        </div>
      </div>

      <el-table :data="filtered" border stripe>
        <el-table-column prop="fileNo" label="档案号" width="120" />
        <el-table-column prop="name" label="姓名" width="90" />
        <el-table-column prop="gender" label="性别" width="65" />
        <el-table-column prop="hospitalNo" label="住院号" width="120" />
        <el-table-column label="手机号（脱敏）" width="130">
          <template #default="{ row }">{{ row.phone?.includes('*') ? row.phone : maskPhone(row.phone) }}</template>
        </el-table-column>
        <el-table-column label="家属应急联系" min-width="160">
          <template #default="{ row }">
            <span>{{ row.familyContact || '待完善' }}</span>
            <span v-if="row.familyPhone" style="color:#6b8096;font-size:12px;margin-left:4px;">{{ row.familyPhone }}</span>
          </template>
        </el-table-column>
        <el-table-column label="账号状态" width="110">
          <template #default="{ row }">
            <el-tag size="small" :type="row.userId ? 'success' : 'info'">{{ row.userId ? '已扫码激活' : '待扫码激活' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" min-width="250">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="openDetail(row.id)">查看档案(P-13)</el-button>
            <el-button size="small" type="success" link @click="router.push({ path: '/nurse/plan-gen', query: { patientId: row.id } })">发码/排期(P-17)</el-button>
            <el-button size="small" type="warning" link @click="router.push({ path: '/nurse/assessment', query: { patientId: row.id } })">评估(P-14)</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- P-13 患者档案详情与改绑发起 -->
    <div v-else class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>患者档案详情 <el-tag size="small">P-13 · IF-24 / IF-25</el-tag></h2>
          <p>聚合展示患者基本信息、家属应急信息、手术摘要、历史随访记录，并可发起主管医护改绑/解绑审批申请</p>
        </div>
        <div style="display:flex;gap:8px;align-items:center;">
          <el-select v-model="selectedId" size="small" style="width:200px;" placeholder="选择患者" @change="loadArchive">
            <el-option v-for="p in patients" :key="p.id" :label="`${p.fileNo} - ${p.name}`" :value="p.id" />
          </el-select>
          <el-button size="small" type="warning" @click="showChange = true">发起改绑/解绑申请（IF-25）</el-button>
        </div>
      </div>

      <el-descriptions v-if="curPatient" :column="3" border>
        <el-descriptions-item label="档案号">{{ curPatient.fileNo }}</el-descriptions-item>
        <el-descriptions-item label="姓名">{{ curPatient.name }}</el-descriptions-item>
        <el-descriptions-item label="性别 / 出生日期">{{ curPatient.gender }} / {{ curPatient.birth || '-' }}</el-descriptions-item>
        <el-descriptions-item label="住院号">{{ curPatient.hospitalNo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="脱敏手机号">{{ curPatient.phone?.includes('*') ? curPatient.phone : maskPhone(curPatient.phone) }}</el-descriptions-item>
        <el-descriptions-item label="账号状态">
          <el-tag size="small" :type="curPatient.userId ? 'success' : 'info'">{{ curPatient.userId ? '已扫码激活' : '未激活（待扫码）' }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="家属联系人">{{ curPatient.familyContact || '未填写' }}</el-descriptions-item>
        <el-descriptions-item label="家属联系电话">{{ curPatient.familyPhone || '未填写' }}</el-descriptions-item>
        <el-descriptions-item label="当前主管医护">{{ archive.primaryNurseName || '未绑定（请去 P-17 发码）' }}</el-descriptions-item>
      </el-descriptions>

      <div style="margin:12px 0;display:flex;gap:10px;flex-wrap:wrap;" v-if="curPatient">
        <el-button size="small" type="primary" plain @click="router.push({ path: '/nurse/assessment', query: { patientId: curPatient.id } })">P-14 访前评估</el-button>
        <el-button size="small" type="primary" plain @click="router.push({ path: '/nurse/surgery', query: { patientId: curPatient.id } })">P-15 手术登记</el-button>
        <el-button size="small" type="primary" plain @click="router.push({ path: '/nurse/teaching', query: { patientId: curPatient.id } })">P-16 出院宣教</el-button>
        <el-button size="small" type="success" plain @click="router.push({ path: '/nurse/plan-gen', query: { patientId: curPatient.id } })">P-17 发码/计划</el-button>
      </div>

      <el-divider>手术与出院摘要（{{ archive.surgeries.length }} 条）</el-divider>
      <el-table :data="archive.surgeries" border size="small">
        <el-table-column prop="id" label="手术号" width="75" />
        <el-table-column prop="diagnosis" label="原发病种" width="130" />
        <el-table-column prop="stomaType" label="造口类型" />
        <el-table-column prop="opDate" label="手术日期" width="115" />
        <el-table-column prop="dischargeDate" label="出院日期(D0)" width="120" />
      </el-table>

      <el-divider>历史随访执行记录（{{ archive.followupRecords.length }} 条）</el-divider>
      <el-table :data="archive.followupRecords" border size="small">
        <el-table-column label="随访时点" width="145">
          <template #default="{ row }">{{ planOffsetLabel(row.offsetDays) }}</template>
        </el-table-column>
        <el-table-column prop="methodName" label="方式" width="95" />
        <el-table-column label="接通" width="75">
          <template #default="{ row }"><el-tag size="small" :type="row.reached ? 'success' : 'danger'">{{ row.reached ? '接通' : '未接通' }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="process" label="随访过程" min-width="150" />
        <el-table-column prop="outcome" label="随访结论" min-width="150" />
        <el-table-column label="逾期补录原因" width="140">
          <template #default="{ row }">{{ row.lateReason || '—' }}</template>
        </el-table-column>
        <el-table-column label="联系时间" width="145">
          <template #default="{ row }">{{ formatDateTime(row.contactedAt) }}</template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 新建患者弹窗 -->
    <el-dialog v-model="showCreate" title="新建患者档案（IF-23）" width="500px">
      <el-form :model="newForm" label-width="95px">
        <el-form-item label="姓名" required><el-input v-model="newForm.name" /></el-form-item>
        <el-form-item label="性别" required>
          <el-radio-group v-model="newForm.gender"><el-radio value="男">男</el-radio><el-radio value="女">女</el-radio></el-radio-group>
        </el-form-item>
        <el-form-item label="出生日期"><el-input v-model="newForm.birth" placeholder="YYYY-MM-DD" /></el-form-item>
        <el-form-item label="手机号" required><el-input v-model="newForm.phone" placeholder="11位手机号（库内 AES-GCM 密文存储）" /></el-form-item>
        <el-form-item label="住院号" required><el-input v-model="newForm.hospitalNo" placeholder="如 ZY20261231" /></el-form-item>
        <el-form-item label="家属联系人"><el-input v-model="newForm.familyContact" placeholder="如：张建军（配偶）" /></el-form-item>
        <el-form-item label="家属电话"><el-input v-model="newForm.familyPhone" placeholder="紧急联系人手机号" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreate = false">取消</el-button>
        <el-button type="primary" @click="doCreate">保存档案</el-button>
      </template>
    </el-dialog>

    <!-- 改绑申请弹窗 -->
    <el-dialog v-model="showChange" title="发起主管医护改绑/解绑申请（IF-25）" width="480px">
      <el-form :model="changeForm" label-width="100px">
        <el-form-item label="变更类型">
          <el-radio-group v-model="changeForm.kind">
            <el-radio :value="0">改绑主管医护</el-radio>
            <el-radio :value="1">解除绑定</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="changeForm.kind === 0" label="目标接手医护">
          <el-select v-model="changeForm.targetStaffId" style="width:100%;">
            <el-option v-for="s in store.staff.filter(x => x.id !== 1)" :key="s.id" :label="`${s.name}（${s.title}）`" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="变更理由" required>
          <el-input v-model="changeForm.reason" type="textarea" rows="3" placeholder="填写交接原因，提交后由科室负责人 P-29 审批" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showChange = false">取消</el-button>
        <el-button type="primary" @click="doSubmitChange">提交审批</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAppStore, maskPhone } from '../../stores/appStore'
import { backendApi, syncIfConnected } from '../../api/client'
import { formatDateTime, normalizeBackendPatient, planOffsetLabel } from '../../api/dataHelpers'

const props = defineProps({ mode: { type: String, default: 'list' } })
const route = useRoute()
const router = useRouter()
const store = useAppStore()

const kw = ref('')
const showCreate = ref(false)
const showChange = ref(false)
const patients = ref(store.visiblePatients)
const selectedId = ref(Number(route.query.patientId) || store.visiblePatients[0]?.id || 1)
const archive = reactive({
  patient: null,
  activeBinding: null,
  primaryNurseName: '',
  surgeries: [],
  followupRecords: [],
})

const filtered = computed(() =>
  patients.value.filter(p => !kw.value || p.name.includes(kw.value) || p.fileNo.includes(kw.value))
)
const curPatient = computed(() => archive.patient || patients.value.find(p => p.id === selectedId.value))

const newForm = reactive({ name: '', gender: '男', birth: '1968-06-01', phone: '', hospitalNo: 'ZY20261231', familyContact: '', familyPhone: '' })
const changeForm = reactive({ kind: 0, targetStaffId: 3, reason: '' })

async function loadPatients() {
  try {
    const r = await syncIfConnected(() => backendApi.listPatients(kw.value.trim()))
    if (r.synced && Array.isArray(r.data)) {
      patients.value = r.data.map(normalizeBackendPatient)
      if (patients.value.length && !patients.value.some(p => p.id === selectedId.value)) {
        selectedId.value = patients.value[0].id
      }
    } else {
      patients.value = store.visiblePatients
    }
  } catch {
    patients.value = store.visiblePatients
  }
}

async function loadArchive() {
  if (!selectedId.value) return
  try {
    const r = await syncIfConnected(() => backendApi.getPatientArchive(selectedId.value))
    if (r.synced && r.data) {
      archive.patient = normalizeBackendPatient(r.data.patient)
      archive.activeBinding = r.data.activeBinding
      archive.primaryNurseName = r.data.primaryNurseName || '未绑定'
      archive.surgeries = r.data.surgeries || []
      archive.followupRecords = r.data.followupRecords || []
      return
    }
  } catch {}
  const localP = store.patients.find(p => p.id === selectedId.value)
  const localB = localP ? store.getActiveBinding(localP.id) : null
  archive.patient = localP || null
  archive.activeBinding = localB
  archive.primaryNurseName = localB ? store.getStaffName(localB.staffId) : '未绑定'
  archive.surgeries = store.surgeries.filter(s => s.patientId === selectedId.value).map(s => ({ ...s, opDate: s.surgeryDate }))
  archive.followupRecords = []
}

onMounted(async () => {
  await loadPatients()
  if (props.mode === 'detail') await loadArchive()
})

watch(() => props.mode, async (m) => {
  if (m === 'detail') await loadArchive()
})

watch(() => route.query.patientId, async (pid) => {
  if (pid) {
    selectedId.value = Number(pid)
    if (props.mode === 'detail') await loadArchive()
  }
})

function openDetail(pid) {
  selectedId.value = pid
  router.push({ path: '/nurse/patient-detail', query: { patientId: pid } })
}

async function doCreate() {
  if (!newForm.name || !newForm.phone || !newForm.hospitalNo) {
    ElMessage.warning('请填写姓名、手机号与住院号')
    return
  }
  try {
    const r = await syncIfConnected(() => backendApi.createPatient({
      name: newForm.name.trim(),
      gender: newForm.gender === '女' ? 1 : 0,
      birth: newForm.birth || null,
      phone: newForm.phone.trim(),
      hospitalNo: newForm.hospitalNo.trim(),
      familyContact: newForm.familyContact.trim(),
      familyPhone: newForm.familyPhone.trim(),
    }))
    if (r.synced && r.data) {
      ElMessage.success(`建档成功！档案号 ${r.data.fileNo}，请前往 P-17 签发绑定码`)
      showCreate.value = false
      Object.assign(newForm, { name: '', gender: '男', birth: '1968-06-01', phone: '', hospitalNo: '', familyContact: '', familyPhone: '' })
      await loadPatients()
      return
    }
  } catch (e) {
    ElMessage.error(e.message || '新建患者档案失败')
    return
  }
  const p = store.createPatient({ ...newForm })
  ElMessage.success(`建档成功！档案号 ${p.fileNo}`)
  showCreate.value = false
}

async function doSubmitChange() {
  if (!changeForm.reason.trim()) { ElMessage.warning('请填写变更理由'); return }
  const b = archive.activeBinding
  if (!b) { ElMessage.warning('该患者当前无有效绑定关系'); return }
  try {
    const r = await syncIfConnected(() => backendApi.createChange({
      bindingId: b.id,
      kind: changeForm.kind,
      targetStaffId: changeForm.kind === 0 ? changeForm.targetStaffId : null,
      reason: changeForm.reason.trim(),
    }))
    if (r.synced) {
      ElMessage.success('已提交至科室负责人（P-29 绑定审批）')
      showChange.value = false
      changeForm.reason = ''
      return
    }
  } catch (e) {
    ElMessage.error(e.message || '提交绑定变更失败')
    return
  }
  store.changes.unshift({
    id: Date.now(), bindingId: b.id, patientId: curPatient.value.id, fromStaffId: b.staffId,
    targetStaffId: changeForm.kind === 0 ? changeForm.targetStaffId : null,
    kind: changeForm.kind === 0 ? '改绑主管医护' : '解除绑定', reason: changeForm.reason.trim(),
    state: '待审批', opinion: '', reviewerId: null, createdAt: formatDateTime(new Date().toISOString())
  })
  ElMessage.success('已提交至科室负责人（P-29 绑定审批）')
  showChange.value = false
  changeForm.reason = ''
}
</script>
