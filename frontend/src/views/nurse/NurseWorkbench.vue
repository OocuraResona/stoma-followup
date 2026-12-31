<template>
  <div>
    <div class="kpi-grid">
      <div class="kpi-card">
        <div class="kpi-label">授权可见患者数</div>
        <div class="kpi-value">{{ patients.length }}</div>
        <div class="kpi-foot">仅本人主管 / 建档 / 限时专项授权</div>
      </div>
      <div class="kpi-card warn">
        <div class="kpi-label">今日到期随访</div>
        <div class="kpi-value">{{ duePlans.length }}</div>
        <div class="kpi-foot">需按计划执行并记录联系</div>
      </div>
      <div class="kpi-card danger">
        <div class="kpi-label">逾期未访（待补录）</div>
        <div class="kpi-value">{{ overduePlans.length }}</div>
        <div class="kpi-foot">逾期补录须填原因且原计划日不变</div>
      </div>
      <div class="kpi-card teal">
        <div class="kpi-label">待处理人工咨询</div>
        <div class="kpi-value">{{ myTickets.length }}</div>
        <div class="kpi-foot">急症高危工单自动置顶标红</div>
      </div>
    </div>

    <div class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>今日到期与逾期随访待办 <el-tag size="small">P-11 · IF-21</el-tag></h2>
          <p>严格隔离数据范围：同科非负责医护默认不可见他人患者（可切 nurse_chen 验证限时专项授权效果）</p>
        </div>
        <div>
          <el-button type="primary" size="small" @click="router.push('/nurse/patients')">新建患者档案 (P-12)</el-button>
          <el-button type="success" size="small" @click="router.push('/nurse/plan-gen')">发码与生成计划 (P-17)</el-button>
          <el-button size="small" plain @click="router.push('/nurse/profile')">我的二维码</el-button>
        </div>
      </div>

      <el-table :data="actionPlans" stripe border>
        <el-table-column label="档案号" width="120">
          <template #default="{ row }">{{ patientNameMap[row.patientId]?.fileNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="患者姓名" width="100">
          <template #default="{ row }">{{ patientNameMap[row.patientId]?.name || ('患者#' + row.patientId) }}</template>
        </el-table-column>
        <el-table-column prop="label" label="随访时点" />
        <el-table-column prop="planDate" label="原计划日" width="120" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.state === '逾期' ? 'danger' : row.state === '到期' ? 'warning' : 'info'">{{ row.state }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150">
          <template #default="{ row }">
            <el-button size="small" type="primary" @click="router.push({ path: '/nurse/execute', query: { planId: row.id } })">
              {{ row.state === '逾期' ? '去补录' : '去执行' }} (P-19)
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>本人待办人工咨询 <el-tag size="small" type="warning">IF-14</el-tag></h2>
        </div>
        <el-button size="small" plain @click="router.push('/nurse/tickets')">进入咨询待办 (P-21)</el-button>
      </div>
      <el-table :data="myTickets" border size="small">
        <el-table-column prop="id" label="工单号" width="80" />
        <el-table-column label="患者" width="100">
          <template #default="{ row }">{{ patientNameMap[row.patientId]?.name || ('患者#' + row.patientId) }}</template>
        </el-table-column>
        <el-table-column label="咨询内容">
          <template #default="{ row }">
            <el-tag v-if="String(row.content || '').startsWith('【急症高危')" type="danger" effect="dark" size="small" style="margin-right:6px;">急症高危</el-tag>
            <span>{{ row.content }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="state" label="状态" width="90" />
        <el-table-column prop="createdAt" label="提交时间" width="150" />
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAppStore } from '../../stores/appStore'
import { backendApi, syncIfConnected } from '../../api/client'
import { formatDateTime, normalizeBackendPatient, normalizeBackendPlan } from '../../api/dataHelpers'

const router = useRouter()
const store = useAppStore()

const patients = ref(store.visiblePatients)
const plans = ref([])
const tickets = ref([])

const patientNameMap = computed(() => {
  const m = {}
  patients.value.forEach(p => { m[p.id] = p })
  store.patients.forEach(p => { if (!m[p.id]) m[p.id] = p })
  return m
})

const duePlans = computed(() => plans.value.filter(p => p.state === '到期'))
const overduePlans = computed(() => plans.value.filter(p => p.state === '逾期'))
const actionPlans = computed(() => {
  const urgent = [...overduePlans.value, ...duePlans.value]
  return urgent.length > 0 ? urgent : plans.value.filter(p => p.state === '待访').slice(0, 5)
})
const myTickets = computed(() =>
  tickets.value
    .filter(t => t.state !== '已结束')
    .sort((a, b) => Number(String(b.content || '').startsWith('【急症高危')) - Number(String(a.content || '').startsWith('【急症高危')) || b.id - a.id)
)

async function loadData() {
  try {
    const [ptRes, sgRes, plRes, tkRes] = await Promise.all([
      syncIfConnected(() => backendApi.listPatients()),
      syncIfConnected(() => backendApi.listSurgeries()),
      syncIfConnected(() => backendApi.listPlans()),
      syncIfConnected(() => backendApi.listTickets()),
    ])
    if (ptRes.synced && Array.isArray(ptRes.data)) {
      patients.value = ptRes.data.map(normalizeBackendPatient)
    } else {
      patients.value = store.visiblePatients
    }
    const sgMap = new Map()
    if (sgRes.synced && Array.isArray(sgRes.data)) {
      sgRes.data.forEach(s => sgMap.set(s.id, s))
    }
    if (plRes.synced && Array.isArray(plRes.data)) {
      plans.value = plRes.data.map(pl => normalizeBackendPlan(pl, sgMap))
    } else {
      const visibleIds = new Set(store.visiblePatients.map(p => p.id))
      plans.value = store.plans.filter(p => visibleIds.has(p.patientId))
    }
    if (tkRes.synced && Array.isArray(tkRes.data)) {
      const stMap = { 0: '待受理', 1: '已受理', 2: '已答复', 3: '已结束' }
      tickets.value = tkRes.data.map(t => ({
        id: t.id, patientId: t.patientId, staffId: t.staffId, content: t.content,
        state: stMap[t.state] || '待受理', createdAt: formatDateTime(t.createdAt),
      }))
    } else {
      tickets.value = store.tickets.filter(t => t.staffId === store.session.staffId)
    }
  } catch {
    patients.value = store.visiblePatients
    const visibleIds = new Set(store.visiblePatients.map(p => p.id))
    plans.value = store.plans.filter(p => visibleIds.has(p.patientId))
    tickets.value = store.tickets.filter(t => t.staffId === store.session.staffId)
  }
}

onMounted(loadData)
</script>
