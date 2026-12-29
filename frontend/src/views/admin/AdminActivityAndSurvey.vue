<template>
  <div>
    <!-- P-36 活动管理 -->
    <div v-if="tab === 'activity'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>公益康复活动管理 <el-tag size="small">P-36 · IF-15 / IF-68 / IF-69 / IF-70</el-tag></h2>
          <p>发布公益活动（含地点、计划开始时间、报名截止时间与名额上限），登记实际到场人数与活动小结</p>
        </div>
        <el-button type="primary" size="small" @click="showAct = true">发布新公益活动（IF-68）</el-button>
      </div>

      <el-table :data="store.activities" border stripe>
        <el-table-column prop="title" label="活动主题" />
        <el-table-column prop="location" label="地点" width="190" />
        <el-table-column prop="startsAt" label="计划时间" width="140" />
        <el-table-column prop="signupDeadline" label="报名截止" width="140" />
        <el-table-column label="已报名 / 名额" width="115">
          <template #default="{ row }">{{ activeRegCount(row.id) }} / {{ row.capacity }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="90" />
        <el-table-column label="操作" width="130">
          <template #default="{ row }">
            <el-button size="small" type="success" link @click="openSummary(row)">登记到场小结</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-dialog v-model="showAct" title="发布公益活动（IF-68）" width="480px">
        <el-form :model="actForm" label-width="95px">
          <el-form-item label="活动主题" required><el-input v-model="actForm.title" /></el-form-item>
          <el-form-item label="活动地点" required><el-input v-model="actForm.location" /></el-form-item>
          <el-form-item label="计划时间"><el-input v-model="actForm.startsAt" /></el-form-item>
          <el-form-item label="报名截止"><el-input v-model="actForm.signupDeadline" /></el-form-item>
          <el-form-item label="名额上限"><el-input-number v-model="actForm.capacity" :min="5" :max="200" /></el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showAct = false">取消</el-button>
          <el-button type="primary" @click="saveAct">发布至患者端 H5</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="showSum" title="登记实际开展时间与活动小结（IF-70）" width="460px">
        <el-form label-width="95px">
          <el-form-item label="实际开展"><el-input v-model="sumForm.actualAt" /></el-form-item>
          <el-form-item label="活动小结"><el-input v-model="sumForm.summary" type="textarea" rows="3" /></el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showSum = false">取消</el-button>
          <el-button type="primary" @click="saveSummary">保存结项</el-button>
        </template>
      </el-dialog>
    </div>

    <!-- P-37 设计满意度问卷 -->
    <div v-else-if="tab === 'design'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>设计独立满意度问卷 <el-tag size="small">P-37 · IF-41 / IF-71</el-tag></h2>
          <p>独立于医疗随访量表维护；发布新版本后医护端 P-22 仅可发放已发布版，历史答卷仍引用原版</p>
        </div>
        <el-button type="primary" size="small" @click="publishSurveyVersion">发布问卷新版本（IF-71）</el-button>
      </div>

      <el-table :data="store.surveys[0]?.questions || []" border stripe>
        <el-table-column prop="qid" label="题号" width="75" />
        <el-table-column prop="type" label="题型" width="95">
          <template #default="{ row }">{{ row.type === 'single' ? '单选' : row.type === 'multi' ? '多选' : '简答' }}</template>
        </el-table-column>
        <el-table-column prop="text" label="题目内容" />
        <el-table-column label="必答" width="75"><template #default="{ row }">{{ row.required ? '是' : '否' }}</template></el-table-column>
        <el-table-column label="选项">
          <template #default="{ row }">{{ row.options.join(' / ') || '开放文本作答' }}</template>
        </el-table-column>
      </el-table>
    </div>

    <!-- P-38 满意度问卷统计 -->
    <div v-else class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>满意度问卷回收统计 <el-tag size="small">P-38 · IF-72</el-tag></h2>
          <p>按问卷版本汇总发放数、回收数、回收率及各题选项分布（患者端 P-09 提交后此处实时更新）</p>
        </div>
      </div>

      <div class="kpi-grid">
        <div class="kpi-card">
          <div class="kpi-label">有效发放数</div>
          <div class="kpi-value">{{ store.invitations.length }}</div>
          <div class="kpi-foot">分母为该版本有效发放数</div>
        </div>
        <div class="kpi-card teal">
          <div class="kpi-label">已回收答卷</div>
          <div class="kpi-value">{{ store.responses.length }}</div>
          <div class="kpi-foot">独立回收不混入量表</div>
        </div>
        <div class="kpi-card warn">
          <div class="kpi-label">当前回收率</div>
          <div class="kpi-value">{{ store.invitations.length ? Math.round(store.responses.length / store.invitations.length * 100) + '%' : '0%' }}</div>
          <div class="kpi-foot">随患者提交实时计算</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">当前发布版本</div>
          <div class="kpi-value">{{ store.surveys[0]?.version }}</div>
          <div class="kpi-foot">{{ store.surveys[0]?.status }}</div>
        </div>
      </div>

      <el-table :data="store.responses" border size="small">
        <el-table-column label="提交患者" width="110">
          <template #default="{ row }">{{ store.getPatientById(row.patientId)?.name }}</template>
        </el-table-column>
        <el-table-column label="Q1 沟通满意度" width="130"><template #default="{ row }">{{ row.answers.Q1 }}</template></el-table-column>
        <el-table-column label="Q2 宣教帮助度" width="130"><template #default="{ row }">{{ row.answers.Q2 }}</template></el-table-column>
        <el-table-column label="Q3 期望内容"><template #default="{ row }">{{ (row.answers.Q3 || []).join('、') }}</template></el-table-column>
        <el-table-column label="Q4 改进建议"><template #default="{ row }">{{ row.answers.Q4 || '—' }}</template></el-table-column>
        <el-table-column prop="submittedAt" label="提交时间" width="150" />
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { ElMessage } from 'element-plus'
import { useAppStore } from '../../stores/appStore'

defineProps({ tab: { type: String, default: 'activity' } })
const store = useAppStore()

const showAct = ref(false)
const actForm = reactive({ title: '', location: '重医附一院肠外科示教室', startsAt: '2027-01-16 09:30', signupDeadline: '2027-01-15 18:00', capacity: 25 })
const showSum = ref(false)
const sumForm = reactive({ act: null, actualAt: '2027-01-10 09:35', summary: '活动顺利开展，现场演示造口袋裁剪与皮肤护理，患者反响良好。' })

function activeRegCount(actId) {
  return store.registrations.filter(r => r.activityId === actId && r.status === 1).length
}
function saveAct() {
  if (!actForm.title || !actForm.location) { ElMessage.warning('主题和地点必填'); return }
  store.activities.unshift({ id: Date.now(), deptId: 1, ...actForm, status: '报名中', actualAt: '', summary: '' })
  store.logAudit('发布公益活动', actForm.title)
  ElMessage.success('活动已发布至患者端 H5（P-08）')
  showAct.value = false
  actForm.title = ''
}
function openSummary(row) {
  sumForm.act = row
  showSum.value = true
}
function saveSummary() {
  sumForm.act.actualAt = sumForm.actualAt
  sumForm.act.summary = sumForm.summary
  sumForm.act.status = '已结束'
  store.logAudit('登记活动到场与小结', sumForm.act.title)
  ElMessage.success('活动执行记录与小结已保存')
  showSum.value = false
}
function publishSurveyVersion() {
  const cur = store.surveys[0]
  const nextMinor = Number(cur.version.split('.')[1] || 0) + 1
  const newVer = `v1.${nextMinor}`
  store.surveys.unshift({ ...JSON.parse(JSON.stringify(cur)), id: Date.now(), version: newVer })
  store.logAudit('发布满意度问卷新版本', newVer)
  ElMessage.success(`已发布满意度问卷 ${newVer}，医护端 P-22 可立即选用`)
}
</script>
