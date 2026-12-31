<template>
  <div>
    <div class="page-card" style="padding:12px 18px;">
      <div style="display:flex;align-items:center;justify-content:space-between;flex-wrap:wrap;gap:10px;">
        <div style="display:flex;align-items:center;gap:10px;">
          <b>当前操作患者：</b>
          <el-select v-model="patientId" size="small" style="width:220px;" @change="loadPatientData">
            <el-option v-for="p in patients" :key="p.id" :label="`${p.fileNo} · ${p.name}`" :value="p.id" />
          </el-select>
        </div>
        <el-button-group size="small">
          <el-button :type="tab === 'assessment' ? 'primary' : 'default'" @click="router.push({ path: '/nurse/assessment', query: { patientId } })">P-14 访前评估</el-button>
          <el-button :type="tab === 'surgery' ? 'primary' : 'default'" @click="router.push({ path: '/nurse/surgery', query: { patientId } })">P-15 手术登记</el-button>
          <el-button :type="tab === 'teaching' ? 'primary' : 'default'" @click="router.push({ path: '/nurse/teaching', query: { patientId } })">P-16 出院宣教</el-button>
        </el-button-group>
      </div>
    </div>

    <!-- P-14 访前评估 -->
    <div v-if="tab === 'assessment'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>出院前 4 维访前评估 <el-tag size="small">P-14 · IF-26</el-tag></h2>
          <p>按造口局部、排泄物性状、心理状态、自理能力四维记录；修订时自动递增版本号并留存修订原因</p>
        </div>
      </div>

      <el-form :model="assForm" label-width="110px" style="max-width:760px;">
        <el-form-item label="造口局部状况" required><el-input v-model="assForm.localCond" /></el-form-item>
        <el-form-item label="排泄物性状" required><el-input v-model="assForm.stoolCond" /></el-form-item>
        <el-form-item label="心理与支持" required><el-input v-model="assForm.psychState" /></el-form-item>
        <el-form-item label="自理能力" required><el-input v-model="assForm.selfCare" /></el-form-item>
        <el-form-item label="综合评估意见" required><el-input v-model="assForm.opinion" type="textarea" rows="2" /></el-form-item>
        <el-form-item v-if="assessments.length > 0" label="修订原因" required>
          <el-input v-model="assForm.revisionReason" placeholder="已有评估记录，保存新版本须注明修订原因" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="saveAssessment">保存访前评估（v{{ assessments.length + 1 }}）</el-button>
        </el-form-item>
      </el-form>

      <el-divider>历史评估版本（保留全部快照）</el-divider>
      <el-table :data="assessments" border size="small">
        <el-table-column prop="version" label="版本" width="70">
          <template #default="{ row }">v{{ row.version }}</template>
        </el-table-column>
        <el-table-column prop="localCond" label="造口局部" />
        <el-table-column prop="selfCare" label="自理能力" />
        <el-table-column prop="opinion" label="综合意见" />
        <el-table-column prop="revisionReason" label="修订原因" width="140" />
        <el-table-column prop="assessedAt" label="评估时间" width="145" />
      </el-table>
    </div>

    <!-- P-15 手术登记与更正出院日重排 -->
    <div v-else-if="tab === 'surgery'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>手术与出院信息登记 <el-tag size="small">P-15 · IF-27 / IF-77</el-tag></h2>
          <p>拒绝出院日早于手术日；已排期患者更正出院日时，仅重排未完成随访任务并留痕</p>
        </div>
      </div>

      <el-form :model="surgForm" label-width="105px" style="max-width:680px;">
        <el-form-item label="原发病种" required><el-input v-model="surgForm.diagnosis" placeholder="如：直肠癌 / 结肠癌" /></el-form-item>
        <el-form-item label="造口类型" required>
          <el-select v-model="surgForm.stomaType" style="width:100%;">
            <el-option value="结肠造口（永久）" label="结肠造口（永久）" />
            <el-option value="回肠造口（临时）" label="回肠造口（临时）" />
            <el-option value="结肠造口（临时）" label="结肠造口（临时）" />
          </el-select>
        </el-form-item>
        <el-form-item label="手术日期" required><el-input v-model="surgForm.opDate" placeholder="YYYY-MM-DD" /></el-form-item>
        <el-form-item label="出院日期(D0)" required><el-input v-model="surgForm.dischargeDate" placeholder="YYYY-MM-DD" /></el-form-item>
        <el-form-item>
          <el-button type="primary" @click="saveSurgery">登记新手术记录（IF-27）</el-button>
        </el-form-item>
      </el-form>

      <el-divider>已登记手术记录（支持更正出院日重排 IF-77）</el-divider>
      <el-table :data="surgeries" border size="small">
        <el-table-column prop="id" label="手术号" width="75" />
        <el-table-column prop="diagnosis" label="病种" width="120" />
        <el-table-column prop="stomaType" label="造口类型" width="150" />
        <el-table-column prop="opDate" label="手术日" width="115" />
        <el-table-column prop="dischargeDate" label="出院日(D0)" width="115" />
        <el-table-column label="操作" width="230">
          <template #default="{ row }">
            <el-button size="small" type="warning" link @click="openReschedule(row)">更正出院日重排(IF-77)</el-button>
            <el-button size="small" type="success" link @click="router.push({ path: '/nurse/plan-gen', query: { patientId } })">去生成计划</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-dialog v-model="showResched" title="更正出院日并重排未完成计划（IF-77）" width="460px">
        <el-form label-width="105px">
          <el-form-item label="新出院日期"><el-input v-model="resched.date" placeholder="YYYY-MM-DD" /></el-form-item>
          <el-form-item label="调整原因" required><el-input v-model="resched.reason" placeholder="如：伤口延迟愈合顺延出院 3 天" /></el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showResched = false">取消</el-button>
          <el-button type="primary" @click="doReschedule">确认重排</el-button>
        </template>
      </el-dialog>
    </div>

    <!-- P-16 出院宣教与推送资料 -->
    <div v-else class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>出院宣教记录与宣教资料推送 <el-tag size="small">P-16 · IF-28 / IF-29 / IF-30</el-tag></h2>
          <p>登记出院前例行面对面宣教，重点说明出院后注意事项与后续安排，并向患者 H5 推送已审核宣教资料</p>
        </div>
      </div>

      <el-row :gutter="18">
        <el-col :xs="24" :lg="12" style="margin-bottom:14px;">
          <h4 style="margin:0 0 10px;color:#173a5e;">登记出院宣教记录（IF-29）</h4>
          <el-form :model="teachForm" label-width="85px">
            <el-form-item label="宣教日期"><el-input v-model="teachForm.taughtOn" placeholder="YYYY-MM-DD" /></el-form-item>
            <el-form-item label="宣教主题" required><el-input v-model="teachForm.topic" /></el-form-item>
            <el-form-item label="掌握情况">
              <el-select v-model="teachForm.mastery" style="width:100%;">
                <el-option value="完全掌握（能独立复述并操作）" label="完全掌握（能独立复述并操作）" />
                <el-option value="基本掌握（需家属协助）" label="基本掌握（需家属协助）" />
                <el-option value="部分掌握（出院后重点随访）" label="部分掌握（出院后重点随访）" />
              </el-select>
            </el-form-item>
            <el-form-item><el-button type="primary" @click="saveTeaching">保存宣教记录</el-button></el-form-item>
          </el-form>
        </el-col>
        <el-col :xs="24" :lg="12">
          <h4 style="margin:0 0 10px;color:#173a5e;">推送已审核宣教资料至患者 H5（IF-30）</h4>
          <el-table :data="publishedArticles" border size="small">
            <el-table-column prop="title" label="资料标题" />
            <el-table-column prop="topic" label="分类" width="90" />
            <el-table-column label="操作" width="80">
              <template #default="{ row }">
                <el-button size="small" type="success" link @click="pushArticle(row)">推送</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-col>
      </el-row>

      <el-divider>已保存的出院宣教记录</el-divider>
      <el-table :data="teachings" border size="small">
        <el-table-column prop="taughtOn" label="宣教日期" width="115" />
        <el-table-column prop="topic" label="宣教主题" />
        <el-table-column prop="mastery" label="患者掌握情况" width="240" />
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAppStore } from '../../stores/appStore'
import { backendApi, safeParseJson, syncIfConnected } from '../../api/client'
import { formatDate, formatDateTime, normalizeBackendPatient } from '../../api/dataHelpers'

defineProps({ tab: { type: String, default: 'assessment' } })
const route = useRoute()
const router = useRouter()
const store = useAppStore()

const patients = ref(store.visiblePatients)
const patientId = ref(Number(route.query.patientId) || store.visiblePatients[0]?.id || 1)
const assessments = ref([])
const surgeries = ref([])
const teachings = ref([])
const publishedArticles = ref([])

const assForm = reactive({
  localCond: '造口色泽红润、周围皮肤完整无渗漏',
  stoolCond: '糊状便、排泄通畅',
  psychState: '情绪较稳定，家属照护意愿高',
  selfCare: '已完成 1 次独立更换造口袋考核',
  opinion: '符合出院居家随访标准',
  revisionReason: ''
})
const surgForm = reactive({ diagnosis: '直肠癌', stomaType: '结肠造口（永久）', opDate: '2026-12-22', dischargeDate: '2026-12-31' })
const teachForm = reactive({ taughtOn: '2026-12-31', topic: '居家造口底盘更换与出院饮食注意事项', mastery: '完全掌握（能独立复述并操作）' })
const showResched = ref(false)
const resched = reactive({ surgeryId: null, date: '', reason: '' })

async function loadPatientData() {
  if (!patientId.value) return
  try {
    const [assR, sgR, tcR, artR] = await Promise.all([
      syncIfConnected(() => backendApi.listAssessments(patientId.value)),
      syncIfConnected(() => backendApi.listSurgeries(patientId.value)),
      syncIfConnected(() => backendApi.listTeachings(patientId.value)),
      syncIfConnected(() => backendApi.listArticles()),
    ])
    if (assR.synced && Array.isArray(assR.data)) {
      assessments.value = assR.data.map(a => {
        const items = safeParseJson(a.items, {})
        return {
          id: a.id, version: a.version,
          localCond: items.local || items.localCond || '-',
          selfCare: items.selfCare || '-',
          opinion: a.opinion, revisionReason: a.revisionReason || '',
          assessedAt: formatDateTime(a.assessedAt),
        }
      })
    } else {
      assessments.value = store.assessments.filter(a => a.patientId === patientId.value)
    }
    if (sgR.synced && Array.isArray(sgR.data)) {
      surgeries.value = sgR.data.map(s => ({
        id: s.id, diagnosis: s.diagnosis, stomaType: s.stomaType,
        opDate: formatDate(s.opDate), dischargeDate: formatDate(s.dischargeDate),
      }))
    } else {
      surgeries.value = store.surgeries.filter(s => s.patientId === patientId.value).map(s => ({ ...s, opDate: s.surgeryDate }))
    }
    if (tcR.synced && Array.isArray(tcR.data)) {
      teachings.value = tcR.data.map(t => ({
        id: t.id, taughtOn: formatDate(t.taughtOn), topic: t.topic, mastery: t.mastery,
      }))
    } else {
      teachings.value = store.teachings.filter(t => t.patientId === patientId.value).map(t => ({ ...t, taughtOn: t.teachDate }))
    }
    if (artR.synced && Array.isArray(artR.data)) {
      publishedArticles.value = artR.data.filter(a => a.state === 1)
    } else {
      publishedArticles.value = store.articles.filter(a => a.status === '已发布')
    }
  } catch {
    assessments.value = store.assessments.filter(a => a.patientId === patientId.value)
    surgeries.value = store.surgeries.filter(s => s.patientId === patientId.value).map(s => ({ ...s, opDate: s.surgeryDate }))
    teachings.value = store.teachings.filter(t => t.patientId === patientId.value).map(t => ({ ...t, taughtOn: t.teachDate }))
    publishedArticles.value = store.articles.filter(a => a.status === '已发布')
  }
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
  await loadPatientData()
})

watch(() => route.query.patientId, async (pid) => {
  if (pid) {
    patientId.value = Number(pid)
    await loadPatientData()
  }
})

async function saveAssessment() {
  if (assessments.value.length > 0 && !assForm.revisionReason.trim()) {
    ElMessage.warning('修订已有评估时必须填写修订原因')
    return
  }
  const itemsJson = JSON.stringify({
    local: assForm.localCond,
    stool: assForm.stoolCond,
    psych: assForm.psychState,
    selfCare: assForm.selfCare,
  })
  try {
    const r = await syncIfConnected(() => backendApi.saveAssessment({
      patientId: patientId.value,
      itemsJson,
      opinion: assForm.opinion.trim(),
      revisionReason: assForm.revisionReason.trim() || null,
    }))
    if (r.synced && r.data) {
      ElMessage.success(`访前评估 v${r.data.version} 已落库保存`)
      assForm.revisionReason = ''
      await loadPatientData()
      return
    }
  } catch (e) {
    ElMessage.error(e.message || '保存访前评估失败')
    return
  }
  const ver = assessments.value.length + 1
  store.assessments.unshift({ id: Date.now(), patientId: patientId.value, staffId: store.session.staffId || 2, version: ver, ...assForm, assessedAt: formatDateTime(new Date().toISOString()) })
  ElMessage.success(`访前评估 v${ver} 已保存`)
  assForm.revisionReason = ''
  await loadPatientData()
}

async function saveSurgery() {
  if (surgForm.dischargeDate < surgForm.opDate) {
    ElMessage.error('出院日期不可早于手术日期！')
    return
  }
  try {
    const r = await syncIfConnected(() => backendApi.createSurgery({
      patientId: patientId.value,
      diagnosis: surgForm.diagnosis.trim(),
      stomaType: surgForm.stomaType,
      opDate: surgForm.opDate,
      dischargeDate: surgForm.dischargeDate,
    }))
    if (r.synced && r.data) {
      ElMessage.success(`手术记录 #${r.data.id} 已落库保存，可前往 P-17 生成五次随访计划`)
      await loadPatientData()
      return
    }
  } catch (e) {
    ElMessage.error(e.message || '登记手术记录失败')
    return
  }
  const id = Math.max(0, ...store.surgeries.map(x => x.id)) + 1
  store.surgeries.unshift({ id, patientId: patientId.value, staffId: store.session.staffId || 2, surgeryDate: surgForm.opDate, ...surgForm })
  ElMessage.success('手术记录已保存')
  await loadPatientData()
}

function openReschedule(row) {
  resched.surgeryId = row.id
  resched.date = row.dischargeDate
  resched.reason = ''
  showResched.value = true
}

async function doReschedule() {
  if (!resched.reason.trim()) { ElMessage.warning('请填写调整原因'); return }
  try {
    const r = await syncIfConnected(() => backendApi.correctDischargeDate(resched.surgeryId, resched.date, resched.reason.trim()))
    if (r.synced) {
      ElMessage.success('已更正出院日并重排未完成随访计划')
      showResched.value = false
      await loadPatientData()
      return
    }
  } catch (e) {
    ElMessage.error(e.message || '更正出院日失败')
    return
  }
  const r = store.rescheduleDischarge(resched.surgeryId, resched.date, resched.reason.trim())
  if (!r.ok) { ElMessage.error(r.msg); return }
  ElMessage.success(`已更正出院日并重排 ${r.count} 条未完成随访任务`)
  showResched.value = false
}

async function saveTeaching() {
  if (!teachForm.topic.trim()) { ElMessage.warning('请填写宣教主题'); return }
  try {
    const r = await syncIfConnected(() => backendApi.createTeaching({
      patientId: patientId.value,
      taughtOn: teachForm.taughtOn || null,
      topic: teachForm.topic.trim(),
      mastery: teachForm.mastery,
    }))
    if (r.synced) {
      ElMessage.success('出院宣教记录已落库保存')
      await loadPatientData()
      return
    }
  } catch (e) {
    ElMessage.error(e.message || '保存出院宣教失败')
    return
  }
  store.teachings.unshift({ id: Date.now(), patientId: patientId.value, staffId: store.session.staffId || 2, teachDate: teachForm.taughtOn, ...teachForm })
  ElMessage.success('出院宣教记录已保存')
  await loadPatientData()
}

async function pushArticle(art) {
  try {
    const r = await syncIfConnected(() => backendApi.pushArticle(art.id, patientId.value))
    if (r.synced) {
      ElMessage.success(`已推送《${art.title}》至患者端 H5（P-05）`)
      return
    }
  } catch (e) {
    ElMessage.error(e.message || '推送宣教资料失败')
    return
  }
  store.pushes.unshift({ id: Date.now(), articleId: art.id, patientId: patientId.value, staffId: store.session.staffId || 2, pushedAt: formatDateTime(new Date().toISOString()), readAt: '' })
  ElMessage.success(`已推送《${art.title}》至患者端 H5（P-05）`)
}
</script>
