<template>
  <div class="page-card">
    <div class="page-header-row">
      <div class="page-title-block">
        <h2>签发绑定码与生成五次随访计划 <el-tag size="small">P-17 · IF-31 / IF-32 / IF-77</el-tag></h2>
        <p>未绑定患者先签发 24 小时一次性绑定码；绑定并登记手术后，按出院日一键生成 D0/+7/+30/+90/+180 五次计划</p>
      </div>
      <el-select v-model="patientId" size="small" style="width:230px;" @change="loadPatientContext">
        <el-option v-for="p in patients" :key="p.id" :label="`${p.fileNo} · ${p.name}`" :value="p.id" />
      </el-select>
    </div>

    <el-row :gutter="16" style="margin-bottom:16px;">
      <el-col :xs="24" :lg="12" style="margin-bottom:10px;">
        <div style="background:#f4f8fc;border:1px solid #d5e2ee;border-radius:8px;padding:14px;">
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <strong style="color:#173a5e;">步骤 1：24 小时一次性绑定码（IF-31）</strong>
            <el-tag :type="primaryNurseName !== '未绑定' ? 'success' : 'warning'">
              {{ primaryNurseName !== '未绑定' ? `已绑定：${primaryNurseName}` : '待患者扫码绑定' }}
            </el-tag>
          </div>
          <div style="margin:10px 0;font-size:13px;color:#4a6075;">
            最新有效绑定码：
            <span v-if="latestCode" class="mono-code" style="font-size:15px;font-weight:700;">{{ latestCode.code }}</span>
            <span v-else style="color:#8a9eb2;">点击下方按钮签发新码</span>
            <div v-if="latestCode" style="font-size:12px;color:#6b8096;margin-top:4px;">失效时间：{{ latestCode.expiresAt }}（重发将使旧码立即作废）</div>
          </div>
          <div style="display:flex;gap:8px;">
            <el-button type="primary" size="small" @click="doIssueCode">签发新 24h 绑定码</el-button>
            <el-button v-if="latestCode" size="small" plain type="success" @click="router.push('/scan-bind')">去 P-02 模拟患者扫码</el-button>
          </div>
        </div>
      </el-col>

      <el-col :xs="24" :lg="12">
        <div style="background:#eef7f6;border:1px solid #b8dcd9;border-radius:8px;padding:14px;">
          <strong style="color:#0a5753;display:block;margin-bottom:8px;">步骤 2：依出院日生成五次随访计划（IF-32）</strong>
          <div v-if="patientSurgeries.length === 0" style="font-size:13px;color:#b9770e;">
            该患者尚未登记手术记录，请先前往 <el-button link type="primary" @click="router.push({ path: '/nurse/surgery', query: { patientId } })">P-15 手术登记</el-button>
          </div>
          <div v-else>
            <div style="display:flex;gap:8px;align-items:center;margin-bottom:10px;">
              <el-select v-model="surgeryId" size="small" style="flex:1;" @change="loadPlans">
                <el-option v-for="s in patientSurgeries" :key="s.id" :label="`手术#${s.id} · ${s.diagnosis} · 出院日 ${s.dischargeDate}`" :value="s.id" />
              </el-select>
              <el-button type="success" size="small" @click="doGenerate">一键生成五次计划</el-button>
            </div>
            <div style="font-size:12px;color:#3c5366;">幂等防重：同一手术重复点击不会生成重复计划；更正出院日请前往 P-15。</div>
          </div>
        </div>
      </el-col>
    </el-row>

    <el-table :data="surgeryPlans" border stripe>
      <el-table-column prop="offsetDays" label="偏移天数" width="95">
        <template #default="{ row }">D0 + {{ row.offsetDays }} 天</template>
      </el-table-column>
      <el-table-column prop="label" label="随访时点" />
      <el-table-column prop="planDate" label="计划日期" width="120" />
      <el-table-column label="状态" width="95">
        <template #default="{ row }">
          <el-tag :type="row.state === '已访' ? 'success' : row.state === '逾期' ? 'danger' : row.state === '到期' ? 'warning' : 'info'">{{ row.state }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="adjustReason" label="排期调整说明" />
      <el-table-column label="操作" width="120">
        <template #default="{ row }">
          <el-button size="small" type="primary" link @click="router.push({ path: '/nurse/execute', query: { planId: row.id } })">去执行(P-19)</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAppStore } from '../../stores/appStore'
import { backendApi, syncIfConnected } from '../../api/client'
import { formatDate, formatDateTime, normalizeBackendPatient, normalizeBackendPlan } from '../../api/dataHelpers'

const route = useRoute()
const router = useRouter()
const store = useAppStore()

const patients = ref(store.visiblePatients)
const patientId = ref(Number(route.query.patientId) || store.visiblePatients[0]?.id || 1)
const patientSurgeries = ref([])
const surgeryId = ref(null)
const primaryNurseName = ref('未绑定')
const latestCode = ref(null)
const surgeryPlans = ref([])

async function loadPlans() {
  if (!surgeryId.value) { surgeryPlans.value = []; return }
  try {
    const r = await syncIfConnected(() => backendApi.listPlans(surgeryId.value))
    if (r.synced && Array.isArray(r.data)) {
      const sgMap = new Map([[surgeryId.value, { patientId: patientId.value }]])
      surgeryPlans.value = r.data.map(pl => normalizeBackendPlan(pl, sgMap))
      return
    }
  } catch {}
  surgeryPlans.value = store.plans.filter(p => p.patientId === patientId.value && p.surgeryId === surgeryId.value)
}

async function loadPatientContext() {
  latestCode.value = null
  try {
    const r = await syncIfConnected(() => backendApi.getPatientArchive(patientId.value))
    if (r.synced && r.data) {
      primaryNurseName.value = r.data.primaryNurseName || '未绑定'
      patientSurgeries.value = (r.data.surgeries || []).map(s => ({
        id: s.id, diagnosis: s.diagnosis, dischargeDate: formatDate(s.dischargeDate),
      }))
      surgeryId.value = patientSurgeries.value[0]?.id || null
      await loadPlans()
      return
    }
  } catch {}
  const b = store.getActiveBinding(patientId.value)
  primaryNurseName.value = b ? store.getStaffName(b.staffId) : '未绑定'
  patientSurgeries.value = store.surgeries.filter(s => s.patientId === patientId.value)
  surgeryId.value = patientSurgeries.value[0]?.id || null
  latestCode.value = store.bindCodes.find(bc => bc.patientId === patientId.value && bc.status === 1) || null
  await loadPlans()
}

onMounted(async () => {
  try {
    const r = await syncIfConnected(() => backendApi.listPatients())
    if (r.synced && Array.isArray(r.data)) {
      patients.value = r.data.map(normalizeBackendPatient)
      if (patients.value.length && !patients.value.some(p => p.id === patientId.value)) {
        patientId.value = patients.value[0].id
      }
    }
  } catch {}
  await loadPatientContext()
})

async function doIssueCode() {
  try {
    const r = await syncIfConnected(() => backendApi.issueBindCode(patientId.value))
    if (r.synced && r.data) {
      latestCode.value = { code: r.data.code, expiresAt: formatDateTime(r.data.expiresAt) }
      ElMessage.success(`已签发 24h 绑定码：${r.data.code}（旧码已自动作废）`)
      return
    }
  } catch (e) {
    ElMessage.error(e.message || '签发绑定码失败')
    return
  }
  const rec = store.issueBindCode(patientId.value)
  latestCode.value = rec
  ElMessage.success(`已签发 24h 绑定码：${rec.code}`)
}

async function doGenerate() {
  if (!surgeryId.value) { ElMessage.warning('请先选择手术记录'); return }
  try {
    const r = await syncIfConnected(() => backendApi.generatePlans(surgeryId.value))
    if (r.synced && Array.isArray(r.data)) {
      ElMessage.success(`五次随访计划已生成/同步（共 ${r.data.length} 条）`)
      await loadPlans()
      return
    }
  } catch (e) {
    ElMessage.error(e.message || '生成随访计划失败')
    return
  }
  const res = store.generateFivePlans(surgeryId.value)
  if (res.ok) ElMessage.success(res.msg)
  else ElMessage.warning(res.msg)
  await loadPlans()
}
</script>
