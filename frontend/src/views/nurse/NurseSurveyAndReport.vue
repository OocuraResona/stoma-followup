<template>
  <div>
    <!-- P-22 发放满意度问卷（支持单发 / 批量推送，且展示真实回收态） -->
    <div v-if="tab === 'survey'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>发放独立满意度问卷 <el-tag size="small">P-22 · 课次 16-1</el-tag></h2>
          <p>支持按随访任务手动单发或勾选多条随访任务按批次推送（同一任务同版本自动幂等防重）；也可在 P-19 随访完成时自动推送</p>
        </div>
      </div>

      <el-form inline style="margin-bottom:14px;">
        <el-form-item label="选择随访任务（可多选批量）">
          <el-select v-model="invForm.planIds" multiple collapse-tags style="width:320px;" placeholder="勾选 1 个或多个随访任务">
            <el-option
              v-for="pl in plans"
              :key="pl.id"
              :label="`${patientMap[pl.patientId]?.name || ('患者#' + pl.patientId)} · ${pl.label} (${pl.state})`"
              :value="pl.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="问卷版本">
          <el-select v-model="invForm.surveyId" style="width:260px;">
            <el-option v-for="s in surveys" :key="s.id" :label="`${s.title} (${s.version})`" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="sending" @click="sendSurveyBatch">按批次发放问卷（IF-42）</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="invitations" border size="small">
        <el-table-column prop="id" label="发放号" width="85" />
        <el-table-column label="患者" width="120">
          <template #default="{ row }">{{ row.patientName || patientMap[row.patientId]?.name || '-' }}</template>
        </el-table-column>
        <el-table-column label="对应随访阶段" width="160">
          <template #default="{ row }">
            {{ row.planOffsetDays !== null && row.planOffsetDays !== undefined ? planOffsetLabel(row.planOffsetDays) : `计划 #${row.followupPlanId || row.planId}` }}
          </template>
        </el-table-column>
        <el-table-column label="问卷版本">
          <template #default="{ row }">{{ row.surveyTitle }} ({{ row.surveyVersion }})</template>
        </el-table-column>
        <el-table-column label="回收状态" width="100">
          <template #default="{ row }"><el-tag :type="row.responded ? 'success' : 'warning'">{{ row.responded ? '已回收' : '待填写' }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="sentAt" label="发放时间" width="150" />
        <el-table-column prop="submittedAt" label="患者提交时间" width="150" />
      </el-table>
    </div>

    <!-- P-23 生成康复报告 -->
    <div v-else class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>生成多版本康复分析报告 <el-tag size="small">P-23 · IF-43 / IF-20</el-tag></h2>
          <p>按手术与统计截止日汇总到期完成比及同表同版本维度趋势；补录后可重新生成递增版本，旧版快照完整保留</p>
        </div>
      </div>

      <el-form inline style="margin-bottom:14px;">
        <el-form-item label="患者与手术">
          <el-select v-model="repForm.surgeryId" style="width:300px;" placeholder="选择患者手术记录">
            <el-option
              v-for="sg in surgeries"
              :key="sg.id"
              :label="`${patientMap[sg.patientId]?.name || ('患者#' + sg.patientId)} · 手术#${sg.id} (${sg.diagnosis})`"
              :value="sg.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="统计截止日">
          <el-input v-model="repForm.cutoff" style="width:140px;" placeholder="YYYY-MM-DD" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="sending" @click="doGenReport">生成新版康复报告（IF-43）</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="reports" border stripe>
        <el-table-column label="患者" width="95">
          <template #default="{ row }">{{ patientMap[row.patientId]?.name || ('患者#' + row.patientId) }}</template>
        </el-table-column>
        <el-table-column prop="surgeryId" label="手术号" width="80" />
        <el-table-column prop="cutoff" label="统计截止日" width="115" />
        <el-table-column label="版本号" width="80">
          <template #default="{ row }"><el-tag type="success">v{{ row.version }}</el-tag></template>
        </el-table-column>
        <el-table-column label="完成比例" width="135">
          <template #default="{ row }">
            {{ row.dueCount > 0 ? `${row.doneCount} / ${row.dueCount} (${Math.round(row.doneCount / row.dueCount * 100)}%)` : '暂无到期任务' }}
          </template>
        </el-table-column>
        <el-table-column label="维度趋势摘要">
          <template #default="{ row }">
            <span v-if="!row.trends || row.trends.length === 0" style="color:#8a9eb2;font-size:12px;">暂无计分量表记录</span>
            <span v-for="(tr, idx) in row.trends" :key="idx" style="margin-right:10px;font-size:12px;">
              <b>{{ tr.scaleName || tr.scale }}</b>: {{ formatTrend(tr) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="生成时间" width="150" />
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useAppStore } from '../../stores/appStore'
import { backendApi, safeParseJson, syncIfConnected } from '../../api/client'
import { formatDate, formatDateTime, normalizeBackendPatient, normalizeBackendPlan, planOffsetLabel } from '../../api/dataHelpers'

defineProps({ tab: { type: String, default: 'survey' } })
const store = useAppStore()

const sending = ref(false)
const patients = ref(store.visiblePatients)
const surgeries = ref([])
const plans = ref([])
const surveys = ref([])
const invitations = ref([])
const reports = ref([])

const invForm = reactive({ planIds: [], surveyId: null })
const repForm = reactive({ surgeryId: null, cutoff: '2026-12-31' })

const patientMap = computed(() => {
  const m = {}
  patients.value.forEach(p => { m[p.id] = p })
  store.patients.forEach(p => { if (!m[p.id]) m[p.id] = p })
  return m
})

function formatTrend(tr) {
  if (tr.dimScores && typeof tr.dimScores === 'object') {
    return Object.entries(tr.dimScores).map(([k, v]) => `${k} ${v}分`).join(' / ')
  }
  if (Array.isArray(tr.points) && tr.points.length) {
    return `${tr.dim} ${tr.points[tr.points.length - 1].score}分`
  }
  return '-'
}

async function loadData() {
  try {
    const [ptR, sgR, plR, svR, invR, repR] = await Promise.all([
      syncIfConnected(() => backendApi.listPatients()),
      syncIfConnected(() => backendApi.listSurgeries()),
      syncIfConnected(() => backendApi.listPlans()),
      syncIfConnected(() => backendApi.listSurveys()),
      syncIfConnected(() => backendApi.listEnrichedInvitations()),
      syncIfConnected(() => backendApi.listReports()),
    ])
    if (ptR.synced && Array.isArray(ptR.data)) {
      patients.value = ptR.data.map(normalizeBackendPatient)
    }
    const sgMap = new Map()
    if (sgR.synced && Array.isArray(sgR.data)) {
      surgeries.value = sgR.data
      sgR.data.forEach(s => sgMap.set(s.id, s))
      if (!repForm.surgeryId && surgeries.value.length) repForm.surgeryId = surgeries.value[0].id
    } else {
      surgeries.value = store.surgeries
      if (!repForm.surgeryId && surgeries.value.length) repForm.surgeryId = surgeries.value[0].id
    }
    if (plR.synced && Array.isArray(plR.data)) {
      plans.value = plR.data.map(pl => normalizeBackendPlan(pl, sgMap))
      if (invForm.planIds.length === 0 && plans.value.length) {
        const pick = plans.value.find(p => p.state === '已访') || plans.value[0]
        invForm.planIds = [pick.id]
      }
    } else {
      plans.value = store.plans
      if (invForm.planIds.length === 0 && plans.value.length) invForm.planIds = [plans.value[0].id]
    }
    if (svR.synced && Array.isArray(svR.data)) {
      surveys.value = svR.data.filter(s => s.status === 1)
      if (!invForm.surveyId && surveys.value.length) invForm.surveyId = surveys.value[0].id
    } else {
      surveys.value = store.surveys.filter(s => s.status === '已发布')
      if (!invForm.surveyId && surveys.value.length) invForm.surveyId = surveys.value[0].id
    }
    if (invR.synced && Array.isArray(invR.data)) {
      invitations.value = invR.data.map(i => ({
        ...i,
        sentAt: formatDateTime(i.sentAt),
        submittedAt: formatDateTime(i.submittedAt) || '-',
      }))
    } else {
      invitations.value = store.invitations.map(i => {
        const sv = store.surveys.find(s => s.id === i.surveyId)
        return {
          ...i, followupPlanId: i.planId, surveyTitle: sv?.title || '', surveyVersion: sv?.version || '',
          responded: i.status === '已回收', submittedAt: '-',
        }
      })
    }
    if (repR.synced && Array.isArray(repR.data)) {
      reports.value = repR.data.map(r => ({
        ...r,
        cutoff: formatDate(r.cutoff),
        trends: safeParseJson(r.trends, []),
        createdAt: formatDateTime(r.createdAt),
      }))
    } else {
      reports.value = store.reports
    }
  } catch {
    surgeries.value = store.surgeries
    plans.value = store.plans
    surveys.value = store.surveys.filter(s => s.status === '已发布')
    reports.value = store.reports
  }
}

onMounted(loadData)

async function sendSurveyBatch() {
  if (!invForm.surveyId || invForm.planIds.length === 0) {
    ElMessage.warning('请至少选择 1 个随访任务和 1 份已发布问卷')
    return
  }
  sending.value = true
  try {
    let okCount = 0
    for (const pid of invForm.planIds) {
      const r = await syncIfConnected(() => backendApi.dispatchSurvey(invForm.surveyId, pid))
      if (r.synced) okCount++
    }
    if (okCount > 0) {
      ElMessage.success(`已成功向 ${okCount} 个随访任务发放满意度问卷（患者 H5 P-09 立即可填）`)
      await loadData()
      return
    }
  } catch (e) {
    ElMessage.error(e.message || '发放满意度问卷失败')
    return
  } finally {
    sending.value = false
  }
  invForm.planIds.forEach(pid => {
    const pl = plans.value.find(x => x.id === pid)
    store.invitations.unshift({
      id: Date.now() + pid, surveyId: invForm.surveyId, planId: pid, patientId: pl?.patientId || 1,
      staffId: store.session.staffId || 2, status: '待填写', sentAt: formatDateTime(new Date().toISOString())
    })
  })
  ElMessage.success('已发放满意度问卷')
  await loadData()
}

async function doGenReport() {
  if (!repForm.surgeryId) { ElMessage.warning('请先选择手术记录'); return }
  sending.value = true
  try {
    const r = await syncIfConnected(() => backendApi.generateReport(repForm.surgeryId, repForm.cutoff || null))
    if (r.synced && r.data) {
      ElMessage.success(`已生成康复报告 v${r.data.version}（已同步至患者端 P-10）`)
      await loadData()
      return
    }
  } catch (e) {
    ElMessage.error(e.message || '生成康复报告失败')
    return
  } finally {
    sending.value = false
  }
  const sg = surgeries.value.find(s => s.id === repForm.surgeryId)
  if (!sg) return
  const rep = store.generateReport(sg.patientId, sg.id, repForm.cutoff)
  ElMessage.success(`已生成康复报告 v${rep.version}`)
  await loadData()
}
</script>
