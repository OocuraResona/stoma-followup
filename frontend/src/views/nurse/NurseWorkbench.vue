<template>
  <div>
    <div class="kpi-grid">
      <div class="kpi-card">
        <div class="kpi-label">授权可见患者数</div>
        <div class="kpi-value">{{ store.visiblePatients.length }}</div>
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
        <div class="kpi-foot">24h 未受理将提醒科室负责人</div>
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
        </div>
      </div>

      <el-table :data="actionPlans" stripe border>
        <el-table-column label="档案号" width="120">
          <template #default="{ row }">{{ store.getPatientById(row.patientId)?.fileNo }}</template>
        </el-table-column>
        <el-table-column label="患者姓名" width="100">
          <template #default="{ row }">{{ store.getPatientById(row.patientId)?.name }}</template>
        </el-table-column>
        <el-table-column prop="label" label="随访时点" />
        <el-table-column prop="planDate" label="原计划日" width="120" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.state === '逾期' ? 'danger' : 'warning'">{{ row.state }}</el-tag>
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
          <template #default="{ row }">{{ store.getPatientById(row.patientId)?.name }}</template>
        </el-table-column>
        <el-table-column prop="content" label="咨询内容" />
        <el-table-column prop="state" label="状态" width="90" />
        <el-table-column prop="createdAt" label="提交时间" width="150" />
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { useAppStore } from '../../stores/appStore'

const router = useRouter()
const store = useAppStore()

const myVisibleIds = computed(() => new Set(store.visiblePatients.map(p => p.id)))
const duePlans = computed(() => store.plans.filter(p => myVisibleIds.value.has(p.patientId) && p.state === '到期'))
const overduePlans = computed(() => store.plans.filter(p => myVisibleIds.value.has(p.patientId) && p.state === '逾期'))
const actionPlans = computed(() => [...overduePlans.value, ...duePlans.value])
const myTickets = computed(() => store.tickets.filter(t => t.staffId === store.session.staffId && t.state !== '已结束'))
</script>
