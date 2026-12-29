<template>
  <div>
    <!-- P-22 发放满意度问卷 -->
    <div v-if="tab === 'survey'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>发放独立满意度问卷 <el-tag size="small">P-22 · IF-41 / IF-42</el-tag></h2>
          <p>仅可发放科室负责人已发布版本（医护不可编辑题目）；回收独立统计，不影响康复报告生成</p>
        </div>
      </div>

      <el-form inline style="margin-bottom:14px;">
        <el-form-item label="选择患者">
          <el-select v-model="invForm.patientId" style="width:180px;">
            <el-option v-for="p in store.visiblePatients" :key="p.id" :label="`${p.fileNo} · ${p.name}`" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="问卷版本">
          <el-select v-model="invForm.surveyId" style="width:260px;">
            <el-option v-for="s in store.surveys.filter(x => x.status === '已发布')" :key="s.id" :label="`${s.title} (${s.version})`" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="sendSurvey">发放问卷至患者 H5（IF-42）</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="store.invitations" border size="small">
        <el-table-column prop="id" label="发放号" width="90" />
        <el-table-column label="患者" width="100">
          <template #default="{ row }">{{ store.getPatientById(row.patientId)?.name }}</template>
        </el-table-column>
        <el-table-column label="问卷版本">
          <template #default="{ row }">{{ store.surveys.find(s => s.id === row.surveyId)?.title }} ({{ store.surveys.find(s => s.id === row.surveyId)?.version }})</template>
        </el-table-column>
        <el-table-column prop="status" label="回收状态" width="100">
          <template #default="{ row }"><el-tag :type="row.status === '已回收' ? 'success' : 'warning'">{{ row.status }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="sentAt" label="发放时间" width="150" />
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
        <el-form-item label="患者">
          <el-select v-model="repForm.patientId" style="width:180px;">
            <el-option v-for="p in store.visiblePatients" :key="p.id" :label="`${p.fileNo} · ${p.name}`" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="统计截止日">
          <el-input v-model="repForm.cutoff" style="width:140px;" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="doGenReport">生成新版康复报告（IF-43）</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="visibleReports" border stripe>
        <el-table-column label="患者" width="95">
          <template #default="{ row }">{{ store.getPatientById(row.patientId)?.name }}</template>
        </el-table-column>
        <el-table-column prop="surgeryId" label="手术号" width="80" />
        <el-table-column prop="cutoff" label="统计截止日" width="115" />
        <el-table-column label="版本号" width="80">
          <template #default="{ row }"><el-tag type="success">v{{ row.version }}</el-tag></template>
        </el-table-column>
        <el-table-column label="完成比例" width="130">
          <template #default="{ row }">
            {{ row.dueCount > 0 ? `${row.doneCount} / ${row.dueCount} (${Math.round(row.doneCount / row.dueCount * 100)}%)` : '暂无到期任务' }}
          </template>
        </el-table-column>
        <el-table-column label="维度趋势摘要">
          <template #default="{ row }">
            <span v-for="tr in row.trends" :key="tr.scale + tr.dim" style="margin-right:10px;font-size:12px;">
              {{ tr.dim }}: <b>{{ tr.points[tr.points.length - 1]?.score }}</b>
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="生成时间" width="150" />
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { reactive, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { useAppStore } from '../../stores/appStore'

defineProps({ tab: { type: String, default: 'survey' } })
const store = useAppStore()
const invForm = reactive({ patientId: store.visiblePatients[0]?.id || 1, surveyId: 1 })
const repForm = reactive({ patientId: store.visiblePatients[0]?.id || 1, cutoff: '2026-12-29' })

const visibleIds = computed(() => new Set(store.visiblePatients.map(p => p.id)))
const visibleReports = computed(() => store.reports.filter(r => visibleIds.value.has(r.patientId)))

function sendSurvey() {
  store.invitations.unshift({
    id: Date.now(), surveyId: invForm.surveyId, planId: 5, patientId: invForm.patientId,
    staffId: store.session.staffId || 2, status: '待填写', sentAt: '2026-12-29 11:06'
  })
  store.logAudit('发放满意度问卷', `患者#${invForm.patientId} <- 问卷#${invForm.surveyId}`)
  ElMessage.success('已推送至患者端 H5（P-09 填写满意度问卷）')
}

function doGenReport() {
  const surg = store.surgeries.find(s => s.patientId === repForm.patientId)
  if (!surg) { ElMessage.warning('该患者暂无手术记录'); return }
  const rep = store.generateReport(repForm.patientId, surg.id, repForm.cutoff)
  ElMessage.success(`已生成康复报告 v${rep.version}（已同步至患者端 P-10）`)
}
</script>
