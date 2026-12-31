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

    <!-- P-30 随访计划、随访记录与任务监控（课次 11-3 / 11-4） -->
    <div v-else>
      <div class="kpi-grid">
        <div class="kpi-card">
          <div class="kpi-label">科室随访总计划</div>
          <div class="kpi-value">{{ allPlans.length }}</div>
          <div class="kpi-foot">重医附一院 · 肠外科</div>
        </div>
        <div class="kpi-card teal">
          <div class="kpi-label">已完成随访记录</div>
          <div class="kpi-value">{{ allPlans.filter(p => p.stateText === '已访').length }}</div>
          <div class="kpi-foot">已提交正式结果与量表</div>
        </div>
        <div class="kpi-card danger">
          <div class="kpi-label">逾期未访</div>
          <div class="kpi-value">{{ allPlans.filter(p => p.stateText === '逾期').length }}</div>
          <div class="kpi-foot">需督促主管医护补录</div>
        </div>
        <div class="kpi-card warn">
          <div class="kpi-label">待重试失败提醒</div>
          <div class="kpi-value">{{ failedNotices.length }}</div>
          <div class="kpi-foot">到期提醒 / 24h 工单超时</div>
        </div>
      </div>

      <div class="page-card">
        <el-tabs v-model="activeSubTab">
          <!-- Tab 1: 随访计划明细（课次 11-3） -->
          <el-tab-pane label="随访计划管理（课次 11-3）" name="plans">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;gap:10px;flex-wrap:wrap;">
              <div style="font-size:13px;color:#5b7085;">
                覆盖任务名称、任务类型、推荐随访量表、主管医护、出院偏移策略与计划状态控制（暂停/恢复）
              </div>
              <el-radio-group v-model="planStateFilter" size="small">
                <el-radio-button value="">全部</el-radio-button>
                <el-radio-button value="待访">待访</el-radio-button>
                <el-radio-button value="到期">到期</el-radio-button>
                <el-radio-button value="逾期">逾期</el-radio-button>
                <el-radio-button value="已访">已访</el-radio-button>
                <el-radio-button value="暂停">暂停</el-radio-button>
              </el-radio-group>
            </div>
            <el-table :data="filteredPlans" border size="small" stripe>
              <el-table-column label="患者" width="140">
                <template #default="{ row }">{{ row.fileNo }} · {{ row.patientName }}</template>
              </el-table-column>
              <el-table-column prop="taskName" label="任务名称" width="150" />
              <el-table-column prop="taskType" label="任务类型" width="90" />
              <el-table-column prop="recommendedScale" label="配套随访量表" min-width="180" />
              <el-table-column prop="staffName" label="负责医护" width="95" />
              <el-table-column prop="strategy" label="随访策略" width="115" />
              <el-table-column prop="planDate" label="计划日期" width="105" />
              <el-table-column label="状态" width="85">
                <template #default="{ row }">
                  <el-tag size="small" :type="stateTag(row.stateText)">{{ row.stateText }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="110">
                <template #default="{ row }">
                  <el-button v-if="row.stateText !== '已访' && row.stateText !== '暂停'" size="small" link type="warning" @click="togglePause(row, true)">暂停</el-button>
                  <el-button v-else-if="row.stateText === '暂停'" size="small" link type="success" @click="togglePause(row, false)">恢复</el-button>
                  <span v-else style="font-size:12px;color:#8a9eb2;">已锁定</span>
                </template>
              </el-table-column>
            </el-table>
          </el-tab-pane>

          <!-- Tab 2: 随访记录明细（课次 11-4） -->
          <el-tab-pane label="随访记录总览（课次 11-4）" name="records">
            <div style="font-size:13px;color:#5b7085;margin-bottom:12px;">
              汇总科室所有随访执行记录：实际联系时间、随访方式、随访过程与结论、关联填写的 01–05 量表维度得分及逾期补录说明
            </div>
            <el-table :data="allRecords" border size="small" stripe>
              <el-table-column label="患者" width="135">
                <template #default="{ row }">{{ row.fileNo }} · {{ row.patientName }}</template>
              </el-table-column>
              <el-table-column prop="taskName" label="随访节点" width="140" />
              <el-table-column prop="staffName" label="执行医护" width="90" />
              <el-table-column prop="methodName" label="随访方式" width="100" />
              <el-table-column prop="contactedAt" label="执行时间" width="145" />
              <el-table-column prop="outcome" label="随访结论" min-width="180" />
              <el-table-column label="量表与得分" min-width="180">
                <template #default="{ row }">
                  <div v-for="(sr, idx) in row.scaleRecords" :key="idx" style="font-size:12px;">
                    <el-tag size="small" type="info">{{ sr.scaleName }}</el-tag>
                    <span style="margin-left:4px;color:#087b76;">{{ sr.scores || '定性表不算分' }}</span>
                  </div>
                  <span v-if="!row.scaleRecords?.length" style="color:#99aabb;">无量表</span>
                </template>
              </el-table-column>
            </el-table>
          </el-tab-pane>

          <!-- Tab 3: 医护进度统计与失败提醒重试 -->
          <el-tab-pane label="医护进度与提醒监控" name="overview">
            <h4 style="margin:0 0 10px;color:#153654;">按主管医护汇总</h4>
            <el-table :data="nurseStats" border size="small" style="margin-bottom:20px;">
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

            <h4 style="margin:0 0 10px;color:#153654;">失败提醒重试队列（IF-07 / IF-58）</h4>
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
          </el-tab-pane>
        </el-tabs>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { useAppStore } from '../../stores/appStore'
import { backendApi, syncIfConnected } from '../../api/client'

const props = defineProps({ tab: { type: String, default: 'monitor' } })
const store = useAppStore()
const activeSubTab = ref('plans')
const planStateFilter = ref('')
const remotePlans = ref(null)
const remoteRecords = ref(null)

const STATE_NUM_TO_TEXT = { 0: '待访', 1: '到期', 2: '已访', 3: '逾期', 4: '暂停' }

function recScaleByOffset(off) {
  if (off === 0) return '01 出院前评估 + 04 健康教育'
  if (off === 7) return '02 自我护理 + 04 健康教育'
  if (off === 30) return '02 自我护理 + 03 心理社会'
  if (off === 90) return '02 自我护理 + 03 心理社会 + 05 原发病监测'
  return '02~05 综合评估量表'
}

const allPlans = computed(() => {
  if (remotePlans.value) {
    return remotePlans.value.map(p => ({ ...p, stateText: STATE_NUM_TO_TEXT[p.state] || '待访' }))
  }
  return store.plans.map(p => {
    const pt = store.getPatientById(p.patientId)
    return {
      id: p.id,
      fileNo: pt?.fileNo || '',
      patientName: pt?.name || '',
      taskName: p.label,
      taskType: p.offsetDays === 0 ? '院内初访' : '周期随访',
      recommendedScale: recScaleByOffset(p.offsetDays),
      staffId: p.staffId,
      staffName: store.getStaffName(p.staffId),
      strategy: `出院日 +${p.offsetDays} 天`,
      planDate: p.planDate,
      stateText: p.state,
      raw: p,
    }
  })
})

const filteredPlans = computed(() => {
  if (!planStateFilter.value) return allPlans.value
  return allPlans.value.filter(p => p.stateText === planStateFilter.value)
})

const allRecords = computed(() => {
  if (remoteRecords.value) return remoteRecords.value
  return store.results.map(r => {
    const pl = store.plans.find(p => p.id === r.planId)
    const pt = pl ? store.getPatientById(pl.patientId) : null
    const att = store.attempts.find(a => a.id === r.attemptId)
    const md = att ? store.methods.find(m => m.id === att.methodId) : null
    const srs = store.scaleRecords.filter(sr => sr.planId === r.planId).map(sr => ({
      scaleName: sr.scaleName,
      scores: sr.scorable ? JSON.stringify(sr.dimScores) : null,
    }))
    return {
      attemptId: r.attemptId,
      fileNo: pt?.fileNo || '',
      patientName: pt?.name || '',
      taskName: pl?.label || '',
      staffName: store.getStaffName(r.staffId),
      methodName: md?.name || '电话随访',
      contactedAt: r.submittedAt,
      outcome: r.conclusion,
      scaleRecords: srs,
    }
  })
})

const failedNotices = computed(() => store.notices.filter(n => n.status === '投递失败'))

const nurseStats = computed(() =>
  store.staff.filter(s => s.id !== 1).map(s => {
    const pls = allPlans.value.filter(p => p.staffId === s.id)
    return {
      name: s.name,
      total: pls.length,
      done: pls.filter(p => p.stateText === '已访').length,
      due: pls.filter(p => p.stateText === '到期').length,
      overdue: pls.filter(p => p.stateText === '逾期').length,
    }
  })
)

async function loadTab(tabName) {
  try {
    if (tabName === 'approval') {
      const r = await syncIfConnected(() => backendApi.listChanges())
      if (r.synced && Array.isArray(r.data)) {
        const stMap = { 0: '待审批', 1: '已批准', 2: '已驳回' }
        store.changes = r.data.map(c => ({
          id: c.id,
          bindingId: c.bindingId,
          patientId: c.patientId,
          fromStaffId: c.fromStaffId,
          targetStaffId: c.targetStaffId,
          kind: c.kind === 0 ? '改绑主管医护' : '解除绑定',
          reason: c.reason,
          state: stMap[c.state] || '待审批',
          opinion: c.opinion || '',
          createdAt: String(c.createdAt || '').replace('T', ' ').slice(0, 16),
        }))
      }
    } else {
      const [r1, r2, r3] = await Promise.all([
        syncIfConnected(() => backendApi.listAdminFollowupPlans()),
        syncIfConnected(() => backendApi.listAdminFollowupRecords()),
        syncIfConnected(() => backendApi.listNotices()),
      ])
      if (r1.synced && Array.isArray(r1.data)) remotePlans.value = r1.data
      if (r2.synced && Array.isArray(r2.data)) remoteRecords.value = r2.data
      if (r3.synced && Array.isArray(r3.data) && r3.data.length > 0) {
        store.notices = r3.data.map(n => ({
          id: n.id,
          userId: n.userId,
          type: n.eventRef?.startsWith('TICKET') ? '咨询 24h 未受理超时' : (n.eventRef?.startsWith('PLAN') ? '随访到期提醒' : '宣教推送提醒'),
          receiver: store.users.find(u => u.id === n.userId)?.displayName || ('用户#' + n.userId),
          content: n.body,
          status: n.state === 1 ? '已送达' : (n.state === 2 ? '投递失败' : '待发送'),
          failReason: n.errorText || '',
          retries: n.retries || 0,
          createdAt: String(n.createdAt || '').replace('T', ' ').slice(0, 16),
        }))
      }
    }
  } catch {}
}

watch(() => props.tab, (t) => loadTab(t), { immediate: true })

function stateTag(st) {
  return ({ '已访': 'success', '逾期': 'danger', '到期': 'warning', '暂停': 'info' })[st] || ''
}

async function togglePause(row, pause) {
  const nextStateNum = pause ? 4 : 0
  const reason = pause ? '管理端临时暂停随访计划' : '管理端恢复随访计划'
  try {
    await syncIfConnected(() => backendApi.updatePlanState(row.id, nextStateNum, reason))
    if (remotePlans.value) {
      const target = remotePlans.value.find(p => p.id === row.id)
      if (target) target.state = nextStateNum
    } else if (row.raw) {
      row.raw.state = pause ? '暂停' : '待访'
      row.raw.adjustReason = reason
    }
    store.logAudit(pause ? '暂停随访计划' : '恢复随访计划', `${row.patientName} ${row.taskName}`)
    ElMessage.success(pause ? '计划已暂停' : '计划已恢复')
  } catch (e) { ElMessage.error(e.message) }
}

async function approve(row, ok) {
  try {
    await syncIfConnected(() => backendApi.reviewChange(row.id, ok, ok ? '同意变更' : '暂不同意'))
    row.state = ok ? '已批准' : '已驳回'
    row.reviewerId = 1
    if (ok) {
      const oldB = store.bindings.find(b => b.id === row.bindingId)
      if (oldB) { oldB.active = false; oldB.endAt = '2026-12-31 09:08' }
      if (row.targetStaffId) {
        store.bindings.push({ id: Date.now(), patientId: row.patientId, staffId: row.targetStaffId, active: true, startAt: '2026-12-31 09:08', endAt: null })
        store.plans.forEach(p => { if (p.patientId === row.patientId && p.state !== '已访') p.staffId = row.targetStaffId })
      }
    }
    store.logAudit(ok ? '批准绑定变更' : '驳回绑定变更', `患者#${row.patientId} (${row.kind})`)
    ElMessage.success(ok ? '已批准变更，历史保留且未完成任务已移交新主管医护' : '已驳回该变更申请')
  } catch (e) { ElMessage.error(e.message) }
}

async function retryNotice(row) {
  try {
    await syncIfConnected(() => backendApi.retryNotice(row.id))
    row.retries += 1
    row.status = '已送达'
    row.failReason = ''
    store.logAudit('重试失败提醒', `${row.type} -> ${row.receiver}`)
    ElMessage.success('提醒重试投递成功！')
  } catch (e) { ElMessage.error(e.message) }
}
</script>
