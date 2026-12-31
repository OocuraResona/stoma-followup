<template>
  <div>
    <!-- P-36 公益活动与成果展示（课次 12-4） -->
    <div v-if="tab === 'activity'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>公益康复活动与成果展示 <el-tag size="small">P-36 · 课次 12-4</el-tag></h2>
          <p>覆盖活动通知发布、患者报名名单与到场签到核对、实际开展登记及成果展示全环节</p>
        </div>
        <el-button type="primary" size="small" @click="showAct = true">发布新公益活动（IF-68）</el-button>
      </div>

      <el-table :data="store.activities" border stripe>
        <el-table-column prop="title" label="活动主题" min-width="200" />
        <el-table-column prop="location" label="地点" width="175" />
        <el-table-column prop="startsAt" label="计划时间" width="135" />
        <el-table-column prop="signupDeadline" label="报名截止" width="135" />
        <el-table-column label="报名 / 名额" width="95">
          <template #default="{ row }">{{ row.signedCount ?? activeRegCount(row.id) }} / {{ row.capacity }}</template>
        </el-table-column>
        <el-table-column label="状态" width="85">
          <template #default="{ row }"><el-tag size="small" :type="row.status === '已结束' ? 'success' : 'primary'">{{ row.status }}</el-tag></template>
        </el-table-column>
        <el-table-column label="操作" width="230">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="openRegs(row)">报名名单/签到</el-button>
            <el-button size="small" type="success" link @click="openSummary(row)">登记结项</el-button>
            <el-button size="small" type="warning" link @click="openShowcase(row)">成果展示</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-dialog v-model="showAct" title="发布公益活动通知（IF-68）" width="480px">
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

      <!-- 报名名单与到场签到抽屉 -->
      <el-drawer v-model="showRegs" :title="`活动报名名单与签到 · ${activeAct?.title || ''}`" size="48%">
        <el-table :data="regList" border size="small">
          <el-table-column prop="fileNo" label="档案号" width="110" />
          <el-table-column prop="patientName" label="患者姓名" width="100" />
          <el-table-column label="报名状态" width="95">
            <template #default="{ row }"><el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '已报名' : '已取消' }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="createdAt" label="报名时间" width="145" />
          <el-table-column label="现场到场签到">
            <template #default="{ row }">
              <el-switch v-if="row.status === 1" :model-value="row.attended === 1 || row.attended === true" active-text="已到场" inactive-text="未签到" @change="(val) => toggleAttend(row, val)" />
              <span v-else style="color:#99aabb;">—</span>
            </template>
          </el-table-column>
        </el-table>
      </el-drawer>

      <el-dialog v-model="showSum" title="登记实际开展时间与活动小结（IF-70）" width="460px">
        <el-form label-width="95px">
          <el-form-item label="实际开展"><el-input v-model="sumForm.actualAt" /></el-form-item>
          <el-form-item label="活动小结"><el-input v-model="sumForm.summary" type="textarea" rows="4" /></el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showSum = false">取消</el-button>
          <el-button type="primary" @click="saveSummary">保存结项与成果</el-button>
        </template>
      </el-dialog>

      <!-- 活动成果展示弹窗 -->
      <el-dialog v-model="showShowcaseDlg" :title="`公益活动成果展示 · ${showcaseAct?.title || ''}`" width="540px">
        <template v-if="showcaseAct">
          <el-descriptions :column="2" border size="small" style="margin-bottom:14px;">
            <el-descriptions-item label="举办地点">{{ showcaseAct.location }}</el-descriptions-item>
            <el-descriptions-item label="实际开展">{{ showcaseAct.actualAt || showcaseAct.startsAt }}</el-descriptions-item>
            <el-descriptions-item label="有效报名人数">{{ showcaseAct.signedCount ?? activeRegCount(showcaseAct.id) }} / {{ showcaseAct.capacity }} 人</el-descriptions-item>
            <el-descriptions-item label="现场签到人数">{{ attendedCount(showcaseAct.id) }} 人</el-descriptions-item>
          </el-descriptions>
          <div style="background:#f4f9fc;border-left:4px solid #087b76;padding:12px 14px;border-radius:6px;line-height:1.7;color:#1f3a52;">
            <div style="font-weight:700;margin-bottom:4px;">活动成果与患者反馈小结</div>
            <div>{{ showcaseAct.summary || '活动正在筹备/进行中，结项登记后此处将展示完整临床宣教成果与病友互动小结。' }}</div>
          </div>
        </template>
      </el-dialog>
    </div>

    <!-- P-37 满意度调查问卷与题目管理（课次 12-1 / 12-2） -->
    <div v-else-if="tab === 'design'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>满意度调查问卷与题目管理 <el-tag size="small">P-37 · 课次 12-1 / 12-2</el-tag></h2>
          <p>独立于医疗随访量表维护；支持新建问卷、增删改题目与选项（单选/多选/简答）并发布新版本</p>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <el-select v-model="selectedSurveyId" size="small" style="width:240px;">
            <el-option v-for="s in store.surveys" :key="s.id" :label="`${s.title} (${s.version})`" :value="s.id" />
          </el-select>
          <el-button size="small" type="success" plain @click="openNewSurvey">新建问卷</el-button>
          <el-button size="small" type="primary" @click="openAddSq">新增题目</el-button>
          <el-button size="small" type="warning" plain @click="publishSurveyVersion">发布新版本（IF-71）</el-button>
        </div>
      </div>

      <el-table :data="currentSurvey?.questions || []" border stripe>
        <el-table-column prop="qid" label="题号" width="75" />
        <el-table-column prop="type" label="题型" width="90">
          <template #default="{ row }">{{ row.type === 'single' ? '单选' : row.type === 'multi' ? '多选' : '简答' }}</template>
        </el-table-column>
        <el-table-column prop="text" label="题目内容" />
        <el-table-column label="必答" width="70"><template #default="{ row }">{{ row.required ? '是' : '否' }}</template></el-table-column>
        <el-table-column label="选项配置">
          <template #default="{ row }">{{ (row.options || []).join(' / ') || '开放文本作答' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="130">
          <template #default="{ row, $index }">
            <el-button size="small" type="primary" link @click="editSq(row, $index)">编辑</el-button>
            <el-button size="small" type="danger" link @click="deleteSq($index)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-dialog v-model="showSqDlg" :title="editSqIdx >= 0 ? '编辑问卷题目' : '新增问卷题目'" width="500px">
        <el-form :model="sqForm" label-width="85px">
          <el-form-item label="题号" required><el-input v-model="sqForm.qid" placeholder="如 Q5" /></el-form-item>
          <el-form-item label="题型">
            <el-radio-group v-model="sqForm.type">
              <el-radio value="single">单选题</el-radio>
              <el-radio value="multi">多选题</el-radio>
              <el-radio value="text">简答题</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="题干内容" required><el-input v-model="sqForm.text" type="textarea" rows="2" /></el-form-item>
          <el-form-item label="是否必答"><el-switch v-model="sqForm.required" /></el-form-item>
          <el-form-item v-if="sqForm.type !== 'text'" label="选项列表">
            <el-input v-model="sqForm.optionsText" type="textarea" rows="3" placeholder="每行一个选项，如：&#10;非常满意&#10;满意&#10;一般&#10;不满意" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showSqDlg = false">取消</el-button>
          <el-button type="primary" @click="saveSq">保存题目</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="showNewSurvey" title="新建满意度调查问卷" width="440px">
        <el-form :model="newSurveyForm" label-width="85px">
          <el-form-item label="问卷标题" required><el-input v-model="newSurveyForm.title" placeholder="如：出院第3个月居家服务满意度问卷" /></el-form-item>
          <el-form-item label="初始版本"><el-input v-model="newSurveyForm.version" /></el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showNewSurvey = false">取消</el-button>
          <el-button type="primary" @click="saveNewSurvey">创建问卷</el-button>
        </template>
      </el-dialog>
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
          <div class="kpi-value">{{ statsDispatched }}</div>
          <div class="kpi-foot">分母为当前有效发放数</div>
        </div>
        <div class="kpi-card teal">
          <div class="kpi-label">已回收答卷</div>
          <div class="kpi-value">{{ statsResponded }}</div>
          <div class="kpi-foot">独立回收不混入量表</div>
        </div>
        <div class="kpi-card warn">
          <div class="kpi-label">当前回收率</div>
          <div class="kpi-value">{{ statsRate }}%</div>
          <div class="kpi-foot">随患者提交实时计算</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">当前发布版本</div>
          <div class="kpi-value">{{ store.surveys[0]?.version || 'v1' }}</div>
          <div class="kpi-foot">{{ store.surveys[0]?.status || '已发布' }}</div>
        </div>
      </div>

      <el-table :data="statsResponses" border size="small">
        <el-table-column label="提交患者" width="120">
          <template #default="{ row }">{{ row.patientName || store.getPatientById(row.patientId)?.name || '-' }}</template>
        </el-table-column>
        <el-table-column label="问卷版本" width="210">
          <template #default="{ row }">{{ row.surveyTitle }} ({{ row.surveyVersion }})</template>
        </el-table-column>
        <el-table-column label="答卷明细（逐题回执）">
          <template #default="{ row }">
            <span v-for="(val, key) in row.answers" :key="key" style="margin-right:12px;">
              <b>{{ key }}:</b> {{ Array.isArray(val) ? (val.join('、') || '—') : (val || '—') }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="submittedAt" label="提交时间" width="150" />
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { useAppStore } from '../../stores/appStore'
import { backendApi, syncIfConnected, toIsoDateTime, safeParseJson } from '../../api/client'

const props = defineProps({ tab: { type: String, default: 'activity' } })
const store = useAppStore()

// Activity state
const showAct = ref(false)
const actForm = reactive({ title: '', location: '重医附一院肠外科示教室', startsAt: '2027-01-16 09:30', signupDeadline: '2027-01-15 18:00', capacity: 25 })
const showSum = ref(false)
const sumForm = reactive({ act: null, actualAt: '2027-01-10 09:35', summary: '活动顺利开展，现场演示造口袋裁剪与皮肤护理，患者反响良好。' })
const showRegs = ref(false)
const activeAct = ref(null)
const regList = ref([])
const showShowcaseDlg = ref(false)
const showcaseAct = ref(null)

// Survey state
const selectedSurveyId = ref(store.surveys[0]?.id || 1)
const currentSurvey = computed(() => store.surveys.find(s => s.id === selectedSurveyId.value) || store.surveys[0])
const showSqDlg = ref(false)
const editSqIdx = ref(-1)
const sqForm = reactive({ qid: '', type: 'single', text: '', required: true, optionsText: '' })
const showNewSurvey = ref(false)
const newSurveyForm = reactive({ title: '', version: 'v1.0' })

// P-38 统计状态（优先真实后端数据，离线时回退 store）
const remoteInvitations = ref(null)
const statsDispatched = computed(() =>
  remoteInvitations.value !== null ? remoteInvitations.value.length : store.invitations.length
)
const statsResponses = computed(() => {
  if (remoteInvitations.value !== null) {
    return remoteInvitations.value
      .filter(i => i.responded)
      .map(i => ({
        id: i.id,
        patientId: i.patientId,
        patientName: i.patientName,
        surveyTitle: i.surveyTitle,
        surveyVersion: String(i.surveyVersion || '').startsWith('v') ? i.surveyVersion : `v${i.surveyVersion || 1}`,
        answers: safeParseJson(i.answers, {}),
        submittedAt: String(i.submittedAt || '').replace('T', ' ').slice(0, 16),
      }))
  }
  return store.responses.map(r => {
    const sv = store.surveys.find(s => s.id === r.surveyId)
    return { ...r, surveyTitle: sv?.title || '', surveyVersion: sv?.version || '' }
  })
})
const statsResponded = computed(() => statsResponses.value.length)
const statsRate = computed(() =>
  statsDispatched.value ? Math.round((statsResponded.value / statsDispatched.value) * 100) : 0
)

async function loadTab(tabName) {
  try {
    if (tabName === 'activity') {
      const r = await syncIfConnected(() => backendApi.listActivities())
      if (r.synced && Array.isArray(r.data) && r.data.length > 0) {
        store.activities = r.data.map(item => {
          const a = item.activity || item
          return {
            id: a.id,
            deptId: a.departmentId || 1,
            title: a.title,
            location: a.location,
            startsAt: String(a.startsAt || '').replace('T', ' ').slice(0, 16),
            signupDeadline: String(a.signupDeadline || '').replace('T', ' ').slice(0, 16),
            capacity: a.capacity,
            signedCount: item.signedCount ?? 0,
            status: a.actualAt ? '已结束' : (a.status === 1 ? '报名中' : '已停用'),
            actualAt: a.actualAt ? String(a.actualAt).replace('T', ' ').slice(0, 16) : '',
            summary: a.summary || '',
          }
        })
      }
    } else {
      const r = await syncIfConnected(() => backendApi.listSurveys())
      if (r.synced && Array.isArray(r.data) && r.data.length > 0) {
        store.surveys = r.data.map(s => ({
          id: s.id,
          version: String(s.version).startsWith('v') ? s.version : `v${s.version}`,
          title: s.title,
          status: s.status === 1 ? '已发布' : '已停用',
          questions: safeParseJson(s.items, []),
        }))
        if (!store.surveys.some(x => x.id === selectedSurveyId.value)) {
          selectedSurveyId.value = store.surveys[0].id
        }
      }
      if (tabName === 'stats') {
        const invR = await syncIfConnected(() => backendApi.listEnrichedInvitations())
        if (invR.synced && Array.isArray(invR.data)) {
          remoteInvitations.value = invR.data
        }
      }
    }
  } catch {}
}

watch(() => props.tab, (t) => loadTab(t), { immediate: true })

function activeRegCount(actId) {
  return store.registrations.filter(r => r.activityId === actId && r.status === 1).length
}
function attendedCount(actId) {
  return store.registrations.filter(r => r.activityId === actId && r.status === 1 && (r.attended === true || r.attended === 1)).length
}

async function saveAct() {
  if (!actForm.title || !actForm.location) { ElMessage.warning('主题和地点必填'); return }
  try {
    const r = await syncIfConnected(() => backendApi.createActivity({
      title: actForm.title, location: actForm.location,
      startsAt: toIsoDateTime(actForm.startsAt), signupDeadline: toIsoDateTime(actForm.signupDeadline), capacity: actForm.capacity
    }))
    store.activities.unshift({ id: r.synced ? r.data.id : Date.now(), deptId: 1, ...actForm, signedCount: 0, status: '报名中', actualAt: '', summary: '' })
    store.logAudit('发布公益活动', actForm.title)
    ElMessage.success('活动已发布至患者端 H5（P-08）')
    showAct.value = false
    actForm.title = ''
  } catch (e) { ElMessage.error(e.message) }
}

async function openRegs(row) {
  activeAct.value = row
  try {
    const r = await syncIfConnected(() => backendApi.listActivityRegistrations(row.id))
    if (r.synced && Array.isArray(r.data)) {
      regList.value = r.data
      showRegs.value = true
      return
    }
  } catch {}
  regList.value = store.registrations
    .filter(x => x.activityId === row.id)
    .map(x => {
      const p = store.getPatientById(x.patientId)
      return { ...x, fileNo: p?.fileNo || '', patientName: p?.name || '', raw: x }
    })
  showRegs.value = true
}

async function toggleAttend(row, val) {
  try {
    await syncIfConnected(() => backendApi.markAttendance(row.id, val ? 1 : 0))
    row.attended = val ? 1 : 0
    if (row.raw) row.raw.attended = val
    store.persist()
    ElMessage.success(val ? '已登记现场到场' : '已取消到场标记')
  } catch (e) { ElMessage.error(e.message) }
}

function openSummary(row) {
  sumForm.act = row
  if (row.summary) sumForm.summary = row.summary
  showSum.value = true
}

async function saveSummary() {
  try {
    await syncIfConnected(() => backendApi.saveActivitySummary(sumForm.act.id, {
      actualAt: toIsoDateTime(sumForm.actualAt), summary: sumForm.summary
    }))
    sumForm.act.actualAt = sumForm.actualAt
    sumForm.act.summary = sumForm.summary
    sumForm.act.status = '已结束'
    store.logAudit('登记活动到场与小结', sumForm.act.title)
    ElMessage.success('活动执行记录与成果小结已保存')
    showSum.value = false
  } catch (e) { ElMessage.error(e.message) }
}

function openShowcase(row) {
  showcaseAct.value = row
  showShowcaseDlg.value = true
}

function openAddSq() {
  editSqIdx.value = -1
  const nextNo = (currentSurvey.value?.questions?.length || 0) + 1
  Object.assign(sqForm, { qid: `Q${nextNo}`, type: 'single', text: '', required: true, optionsText: '非常满意\n满意\n一般\n不满意' })
  showSqDlg.value = true
}

function editSq(row, idx) {
  editSqIdx.value = idx
  Object.assign(sqForm, { qid: row.qid, type: row.type, text: row.text, required: !!row.required, optionsText: (row.options || []).join('\n') })
  showSqDlg.value = true
}

async function persistSurveyQuestions() {
  if (!currentSurvey.value) return
  try {
    await syncIfConnected(() => backendApi.updateSurvey(currentSurvey.value.id, {
      title: currentSurvey.value.title,
      itemsJson: JSON.stringify(currentSurvey.value.questions)
    }))
    store.persist()
  } catch (e) { ElMessage.error(e.message) }
}

async function saveSq() {
  if (!sqForm.qid.trim() || !sqForm.text.trim()) { ElMessage.warning('题号和题干必填'); return }
  const opts = sqForm.type === 'text' ? [] : sqForm.optionsText.split('\n').map(s => s.trim()).filter(Boolean)
  const item = { qid: sqForm.qid.trim(), type: sqForm.type, required: sqForm.required, text: sqForm.text.trim(), options: opts }
  if (editSqIdx.value >= 0) currentSurvey.value.questions[editSqIdx.value] = item
  else currentSurvey.value.questions.push(item)
  await persistSurveyQuestions()
  store.logAudit('维护满意度问卷题目', `${currentSurvey.value.title} · ${item.qid}`)
  ElMessage.success('问卷题目已保存')
  showSqDlg.value = false
}

async function deleteSq(idx) {
  const removed = currentSurvey.value.questions.splice(idx, 1)[0]
  await persistSurveyQuestions()
  store.logAudit('删除满意度问卷题目', `${currentSurvey.value.title} · ${removed?.qid}`)
  ElMessage.warning('题目已删除')
}

function openNewSurvey() {
  Object.assign(newSurveyForm, { title: '', version: 'v1.0' })
  showNewSurvey.value = true
}

async function saveNewSurvey() {
  if (!newSurveyForm.title.trim()) { ElMessage.warning('请填写问卷标题'); return }
  try {
    const r = await syncIfConnected(() => backendApi.createSurvey({
      title: newSurveyForm.title.trim(), version: newSurveyForm.version.trim() || 'v1.0', itemsJson: '[]'
    }))
    const item = { id: r.synced ? r.data.id : Date.now(), version: newSurveyForm.version || 'v1.0', title: newSurveyForm.title.trim(), status: '已发布', questions: [] }
    store.surveys.unshift(item)
    selectedSurveyId.value = item.id
    store.logAudit('新建满意度问卷', item.title)
    ElMessage.success('问卷已创建，可继续添加题目')
    showNewSurvey.value = false
  } catch (e) { ElMessage.error(e.message) }
}

async function publishSurveyVersion() {
  const cur = currentSurvey.value
  const parts = String(cur.version || 'v1.0').replace(/^v/, '').split('.')
  const nextMinor = (Number(parts[1] || 0)) + 1
  const newVer = `v${parts[0] || 1}.${nextMinor}`
  try {
    const r = await syncIfConnected(() => backendApi.createSurvey({
      title: cur.title, version: newVer, itemsJson: JSON.stringify(cur.questions || [])
    }))
    const clone = { ...JSON.parse(JSON.stringify(cur)), id: r.synced ? r.data.id : Date.now(), version: newVer }
    store.surveys.unshift(clone)
    selectedSurveyId.value = clone.id
    store.logAudit('发布满意度问卷新版本', newVer)
    ElMessage.success(`已发布满意度问卷 ${newVer}，医护端 P-22 可立即选用`)
  } catch (e) { ElMessage.error(e.message) }
}
</script>
