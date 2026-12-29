<template>
  <div>
    <!-- P-29 绑定审批 -->
    <div v-if="tab === 'approval'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>主管关系改绑 / 解绑审批 <el-tag size="small">P-29 · IF-56 / IF-57</el-tag></h2>
          <p>审批通过后自动关闭旧绑定、建立新绑定、保留历史记录并将未完成随访任务移交新主管医护</p>
        </div>
      </div>

      <el-table :data="store.changes" border stripe>
        <el-table-column label="患者" width="150">
          <template #default="{ row }">{{ store.getPatientById(row.patientId)?.fileNo }} · {{ store.getPatientById(row.patientId)?.name }}</template>
        </el-table-column>
        <el-table-column prop="kind" label="变更类型" width="120" />
        <el-table-column label="原主管 -> 目标医护" width="170">
          <template #default="{ row }">{{ store.getStaffName(row.fromStaffId) }} → {{ row.targetStaffId ? store.getStaffName(row.targetStaffId) : '无(解绑)' }}</template>
        </el-table-column>
        <el-table-column prop="reason" label="申请理由" />
        <el-table-column label="状态" width="95">
          <template #default="{ row }"><el-tag :type="row.state === '已批准' ? 'success' : row.state === '已驳回' ? 'danger' : 'warning'">{{ row.state }}</el-tag></template>
        </el-table-column>
        <el-table-column label="操作" width="170">
          <template #default="{ row }">
            <template v-if="row.state === '待审批'">
              <el-button size="small" type="success" @click="approve(row, true)">批准</el-button>
              <el-button size="small" type="danger" plain @click="approve(row, false)">驳回</el-button>
            </template>
            <span v-else style="font-size:12px;color:#8a9eb2;">已处理</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- P-30 任务监控与失败提醒重试 -->
    <div v-else>
      <div class="kpi-grid">
        <div class="kpi-card">
          <div class="kpi-label">科室随访总任务</div>
          <div class="kpi-value">{{ store.plans.length }}</div>
          <div class="kpi-foot">重医附一院 · 肠外科</div>
        </div>
        <div class="kpi-card teal">
          <div class="kpi-label">已完成随访</div>
          <div class="kpi-value">{{ store.plans.filter(p => p.state === '已访').length }}</div>
          <div class="kpi-foot">已提交正式结果</div>
        </div>
        <div class="kpi-card danger">
          <div class="kpi-label">逾期未访</div>
          <div class="kpi-value">{{ store.plans.filter(p => p.state === '逾期').length }}</div>
          <div class="kpi-foot">需督促主管医护补录</div>
        </div>
        <div class="kpi-card warn">
          <div class="kpi-label">待重试失败提醒</div>
          <div class="kpi-value">{{ failedNotices.length }}</div>
          <div class="kpi-foot">到期提醒 / 24h 工单超时</div>
        </div>
      </div>

      <div class="page-card">
        <div class="page-header-row">
          <div class="page-title-block">
            <h2>科室随访进度监控（按主管医护汇总） <el-tag size="small">P-30 · IF-06</el-tag></h2>
          </div>
        </div>
        <el-table :data="nurseStats" border size="small">
          <el-table-column prop="name" label="主管医护" width="140" />
          <el-table-column prop="total" label="总计划数" width="110" />
          <el-table-column prop="done" label="已完成" width="110" />
          <el-table-column prop="due" label="今日到期" width="110" />
          <el-table-column prop="overdue" label="逾期未访" width="110" />
          <el-table-column label="完成进度">
            <template #default="{ row }">
              <el-progress :percentage="row.total ? Math.round(row.done / row.total * 100) : 0" />
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div class="page-card">
        <div class="page-header-row">
          <div class="page-title-block">
            <h2>失败提醒重试队列（随访到期 / 24h 咨询超时） <el-tag size="small" type="danger">IF-07 / IF-58</el-tag></h2>
            <p>Spring Task 每日检查随访到期与每 5 分钟扫描 24h 未受理咨询超时；投递失败可在此一键重试</p>
          </div>
        </div>
        <el-table :data="store.notices" border size="small">
          <el-table-column prop="type" label="提醒类型" width="170" />
          <el-table-column prop="receiver" label="接收人" width="150" />
          <el-table-column prop="content" label="提醒内容" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }"><el-tag :type="row.status === '已送达' ? 'success' : 'danger'">{{ row.status }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="retries" label="已重试" width="75" />
          <el-table-column label="操作" width="148">
            <template #default="{ row }">
              <el-button v-if="row.status === '投递失败'" size="small" type="primary" @click="retryNotice(row)">立即重试(IF-58)</el-button>
              <span v-else style="font-size:12px;color:#1e7e34;">已送达</span>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { ElMessage } from 'element-plus'
import { useAppStore } from '../../stores/appStore'

defineProps({ tab: { type: String, default: 'monitor' } })
const store = useAppStore()

const failedNotices = computed(() => store.notices.filter(n => n.status === '投递失败'))

const nurseStats = computed(() =>
  store.staff.filter(s => s.id !== 1).map(s => {
    const pls = store.plans.filter(p => p.staffId === s.id)
    return {
      name: s.name,
      total: pls.length,
      done: pls.filter(p => p.state === '已访').length,
      due: pls.filter(p => p.state === '到期').length,
      overdue: pls.filter(p => p.state === '逾期').length,
    }
  })
)

function approve(row, ok) {
  row.state = ok ? '已批准' : '已驳回'
  row.reviewerId = 1
  if (ok) {
    const oldB = store.bindings.find(b => b.id === row.bindingId)
    if (oldB) { oldB.active = false; oldB.endAt = '2026-12-29 11:08' }
    if (row.targetStaffId) {
      store.bindings.push({ id: Date.now(), patientId: row.patientId, staffId: row.targetStaffId, active: true, startAt: '2026-12-29 11:08', endAt: null })
      store.plans.forEach(p => { if (p.patientId === row.patientId && p.state !== '已访') p.staffId = row.targetStaffId })
    }
  }
  store.logAudit(ok ? '批准绑定变更' : '驳回绑定变更', `患者#${row.patientId} (${row.kind})`)
  ElMessage.success(ok ? '已批准变更，历史保留且未完成任务已移交新主管医护' : '已驳回该变更申请')
}

function retryNotice(row) {
  row.retries += 1
  row.status = '已送达'
  row.failReason = ''
  store.logAudit('重试失败提醒', `${row.type} -> ${row.receiver}`)
  ElMessage.success('提醒重试投递成功！')
}
</script>
