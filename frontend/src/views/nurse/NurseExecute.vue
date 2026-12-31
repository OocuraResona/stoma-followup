<template>
  <div>
    <div class="page-card" style="padding:12px 18px;">
      <div style="display:flex;align-items:center;justify-content:space-between;flex-wrap:wrap;gap:10px;">
        <div style="display:flex;align-items:center;gap:10px;">
          <b>当前随访任务：</b>
          <el-select v-model="planId" size="small" style="width:340px;" @change="loadPlanDetail">
            <el-option
              v-for="pl in visiblePlans"
              :key="pl.id"
              :label="`${patientMap[pl.patientId]?.name || ('患者#' + pl.patientId)} · ${pl.label} (${pl.planDate} / ${pl.state})`"
              :value="pl.id"
            />
          </el-select>
        </div>
        <el-button-group size="small">
          <el-button :type="tab === 'execute' ? 'primary' : 'default'" @click="router.push({ path: '/nurse/execute', query: { planId } })">执行随访</el-button>
          <el-button :type="tab === 'scales' ? 'primary' : 'default'" @click="router.push({ path: '/nurse/scales', query: { planId } })">填写随访量表</el-button>
        </el-button-group>
      </div>
    </div>

    <!-- 执行随访 / 逾期补录 -->
    <div v-if="tab === 'execute'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>执行随访与逾期补录</h2>
          <p>支持电话/微信/面谈记录联系留痕、关联或取消随访量表后提交结果，并可勾选随访完成后自动推送满意度问卷</p>
        </div>
        <el-tag v-if="curPlan" :type="curPlan.state === '逾期' ? 'danger' : curPlan.state === '已访' ? 'success' : 'warning'">
          当前状态：{{ curPlan.state }} ｜ 原计划日：{{ curPlan.planDate }}
        </el-tag>
      </div>

      <el-form :model="execForm" label-width="120px" style="max-width:780px;">
        <el-form-item label="实际随访方式">
          <el-radio-group v-model="execForm.methodId">
            <el-radio v-for="m in methods" :key="m.id" :value="m.id">{{ m.name }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="联系结果">
          <el-radio-group v-model="execForm.reached">
            <el-radio :value="true">已接通（提交正式结果）</el-radio>
            <el-radio :value="false">未接通（仅存联系记录并重试）</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="!execForm.reached" label="计划重试时间">
          <el-input v-model="execForm.nextRetryAt" placeholder="如：2027-01-02 15:00" />
        </el-form-item>
        <template v-else>
          <el-form-item label="已关联量表记录">
            <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
              <el-tag
                v-for="sr in planScaleRecords"
                :key="sr.id"
                type="success"
                :closable="curPlan?.state !== '已访'"
                @close="removeScaleRecord(sr)"
              >
                {{ sr.scaleName }} ({{ sr.version }})
              </el-tag>
              <span v-if="planScaleRecords.length === 0" style="color:#8a9eb2;font-size:12.5px;">尚未填写量表</span>
              <el-button v-if="curPlan?.state !== '已访'" size="small" type="primary" plain @click="router.push({ path: '/nurse/scales', query: { planId } })">添加量表</el-button>
            </div>
            <div v-if="planScaleRecords.length > 0 && curPlan?.state !== '已访'" style="font-size:11.5px;color:#6b8096;margin-top:4px;">
              提示：随访提交前，点击量表标签右侧「×」可直接取消该份关联量表。
            </div>
          </el-form-item>
          <el-form-item v-if="curPlan?.state === '逾期'" label="逾期补录原因" required>
            <el-input v-model="execForm.makeupReason" placeholder="必填：如患者外出未接电话，今日补访完成（原计划日不变）" />
          </el-form-item>
          <el-form-item label="随访过程" required>
            <el-input v-model="execForm.process" type="textarea" rows="2" placeholder="记录电话随访造口护理核查、底盘贴合与饮食指导过程" />
          </el-form-item>
          <el-form-item label="随访结论" required>
            <el-input v-model="execForm.conclusion" type="textarea" rows="2" placeholder="记录评估结论及后续护理建议" />
          </el-form-item>
          <el-form-item label="满意度问卷联动">
            <div style="display:flex;gap:10px;align-items:center;flex-wrap:wrap;">
              <el-checkbox v-model="execForm.autoDispatchSurvey">随访完成后自动推送满意度问卷给该患者</el-checkbox>
              <el-select v-if="execForm.autoDispatchSurvey && surveys.length" v-model="execForm.autoSurveyId" size="small" style="width:260px;">
                <el-option v-for="sv in surveys" :key="sv.id" :label="`${sv.title} (${sv.version})`" :value="sv.id" />
              </el-select>
            </div>
          </el-form-item>
        </template>
        <el-form-item>
          <el-button v-if="!execForm.reached" type="warning" :loading="submitting" @click="saveAttemptOnly">保存未接通记录</el-button>
          <el-button v-else type="primary" :loading="submitting" @click="submitResult">
            {{ curPlan?.state === '逾期' ? '提交逾期补录结果' : '提交随访结果' }}
          </el-button>
        </el-form-item>
      </el-form>

      <el-divider>本任务联系与结果留痕</el-divider>
      <el-table :data="planAttempts" border size="small">
        <el-table-column prop="contactAt" label="联系时间" width="145" />
        <el-table-column prop="methodName" label="方式" width="100" />
        <el-table-column label="是否接通" width="85">
          <template #default="{ row }"><el-tag :type="row.reached ? 'success' : 'danger'">{{ row.reached ? '已接通' : '未接通' }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="process" label="随访过程" min-width="180" />
        <el-table-column prop="outcome" label="随访结论 / 备注" min-width="180" />
        <el-table-column label="逾期补录原因" width="160">
          <template #default="{ row }">
            <el-tag v-if="row.lateReason" type="warning" size="small">{{ row.lateReason }}</el-tag>
            <span v-else style="color:#99aabb;">—</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 填写量表 -->
    <div v-else class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>填写随访量表</h2>
          <p>一次随访可挂接多份独立量表；须填写选表理由；各表分维度独立计分，定性表不算分且严禁跨表累加</p>
        </div>
        <el-select v-model="selectedScaleId" size="small" style="width:320px;">
          <el-option v-for="sc in scales" :key="sc.id" :label="`${sc.code} ${sc.name} (${sc.version})`" :value="sc.id" />
        </el-select>
      </div>

      <el-alert v-if="curScale" :title="curScale.desc" :type="curScale.scorable ? 'info' : 'warning'" :closable="false" style="margin-bottom:14px;" />

      <el-form label-width="105px" style="margin-bottom:14px;">
        <el-form-item label="选表理由" required>
          <el-input v-model="scaleReason" placeholder="必填：结合术后天数和临床需要说明为何选择本量表" style="max-width:600px;" />
        </el-form-item>
      </el-form>

      <el-row :gutter="18" v-if="curScale">
        <el-col :xs="24" :lg="16" style="margin-bottom:12px;">
          <el-table :data="curScale.items" border size="small">
            <el-table-column prop="qid" label="题号" width="60" />
            <el-table-column prop="dim" label="所属维度" width="125" />
            <el-table-column prop="text" label="临床评估条目" min-width="200" />
            <el-table-column label="评估作答" width="220">
              <template #default="{ row }">
                <el-radio-group v-if="row.type === 'bool'" v-model="scaleAns[row.qid]" size="small">
                  <el-radio value="是">是</el-radio>
                  <el-radio value="否">否</el-radio>
                </el-radio-group>
                <el-radio-group v-else v-model="scaleAns[row.qid]" size="small">
                  <el-radio-button v-for="n in ((row.max || 4) + 1)" :key="n - 1" :value="n - 1">{{ n - 1 }}</el-radio-button>
                </el-radio-group>
              </template>
            </el-table-column>
          </el-table>
        </el-col>
        <el-col :xs="24" :lg="8">
          <div style="background:#f4f8fc;border:1px solid #d5e2ee;border-radius:8px;padding:14px;">
            <strong style="color:#173a5e;display:block;margin-bottom:10px;">本表分维度实时计分</strong>
            <div v-if="!curScale.scorable" style="font-size:13px;color:#b9770e;line-height:1.6;">
              本表为<b>定性评估 / 预警监测表</b>，仅留存原始条目作答与临床判断，<b>不计算总分</b>。
            </div>
            <div v-else>
              <div v-for="(val, dim) in liveDimScores" :key="dim" style="display:flex;justify-content:space-between;padding:7px 0;border-bottom:1px solid #e3edf6;font-size:13px;">
                <span>{{ dim }}</span>
                <b style="color:#087b76;">{{ val }} 分</b>
              </div>
              <div style="font-size:11.5px;color:#6b8096;margin-top:8px;">仅按本表当前版本分维度留存，严禁跨表累加。</div>
            </div>
            <el-button type="primary" :loading="submitting" style="width:100%;margin-top:14px;" @click="saveScaleRecord">保存本份量表记录</el-button>
          </div>
        </el-col>
      </el-row>

      <el-divider>本随访任务已保存量表（提交前可取消移除）</el-divider>
      <el-table :data="planScaleRecords" border size="small">
        <el-table-column prop="scaleName" label="量表名称" />
        <el-table-column prop="version" label="版本" width="80" />
        <el-table-column prop="reason" label="选表理由" />
        <el-table-column label="维度计分 / 定性">
          <template #default="{ row }">
            <span v-if="!row.scorable || !row.dimScores">定性记录（不算分）</span>
            <span v-else>{{ Object.entries(row.dimScores).map(([k, v]) => `${k}:${v}分`).join('；') }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="recordedAt" label="保存时间" width="145" />
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-button v-if="curPlan?.state !== '已访'" size="small" type="danger" link @click="removeScaleRecord(row)">取消移除</el-button>
            <span v-else style="color:#99aabb;font-size:12px;">已锁定</span>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAppStore } from '../../stores/appStore'
import { backendApi, safeParseJson, syncIfConnected, toIsoDateTime } from '../../api/client'
import { formatDateTime, normalizeBackendPatient, normalizeBackendPlan } from '../../api/dataHelpers'

defineProps({ tab: { type: String, default: 'execute' } })
const route = useRoute()
const router = useRouter()
const store = useAppStore()

const submitting = ref(false)
const patients = ref(store.visiblePatients)
const visiblePlans = ref([])
const methods = ref(store.methods.filter(m => m.status === 1))
const scales = ref(store.scales)
const surveys = ref([])
const planId = ref(Number(route.query.planId) || 1)
const planAttempts = ref([])
const planScaleRecords = ref([])

const patientMap = computed(() => {
  const m = {}
  patients.value.forEach(p => { m[p.id] = p })
  store.patients.forEach(p => { if (!m[p.id]) m[p.id] = p })
  return m
})

const curPlan = computed(() => visiblePlans.value.find(p => p.id === planId.value))

const execForm = reactive({
  methodId: 2,
  reached: true,
  nextRetryAt: '2027-01-02 15:00',
  makeupReason: '',
  process: '',
  conclusion: '',
  autoDispatchSurvey: true,
  autoSurveyId: 1,
})

const selectedScaleId = ref(2)
const scaleReason = ref('术后居家期复评造口自我护理能力')
const scaleAns = reactive({})
const curScale = computed(() => scales.value.find(s => s.id === selectedScaleId.value) || scales.value[0])

watch(curScale, (sc) => {
  if (!sc) return
  ;(sc.items || []).forEach(it => {
    scaleAns[it.qid] = it.type === 'bool' ? '是' : Math.max(1, Math.floor((it.max || 4) * 0.75))
  })
}, { immediate: true })

const liveDimScores = computed(() => {
  if (!curScale.value || !curScale.value.scorable) return {}
  const map = {}
  ;(curScale.value.items || []).forEach(it => {
    map[it.dim] = (map[it.dim] || 0) + Number(scaleAns[it.qid] || 0)
  })
  return map
})

async function loadPlanDetail() {
  const pl = curPlan.value
  if (!pl) { planAttempts.value = []; planScaleRecords.value = []; return }
  try {
    const r = await syncIfConnected(() => backendApi.getPatientArchive(pl.patientId))
    if (r.synced && r.data) {
      const recs = (r.data.followupRecords || []).filter(x => x.planId === pl.id)
      planAttempts.value = recs.map(x => ({
        id: x.attemptId,
        contactAt: formatDateTime(x.contactedAt),
        methodName: x.methodName || '电话随访',
        reached: x.reached,
        process: x.process || '—',
        outcome: x.outcome || (x.reached ? '已接通（待提交结果）' : `未接通，重试：${formatDateTime(x.retryAt)}`),
        lateReason: x.lateReason || '',
      }))

      // 拉取本任务各次联系挂载的真实量表记录
      const allSc = []
      const scaleById = new Map(scales.value.map(s => [s.id, s]))
      for (const att of planAttempts.value) {
        try {
          const sr = await backendApi.listScaleRecords(att.id)
          ;(sr || []).forEach(item => {
            const sc = scaleById.get(item.scaleId)
            allSc.push({
              id: item.id,
              scaleName: sc ? sc.name : `量表#${item.scaleId}`,
              version: sc ? sc.version : 'v1',
              reason: item.reason,
              scorable: sc ? sc.scorable : Boolean(item.scores),
              dimScores: safeParseJson(item.scores, null),
              recordedAt: formatDateTime(item.createdAt),
            })
          })
        } catch {}
      }
      planScaleRecords.value = allSc
      return
    }
  } catch {}
  planAttempts.value = store.attempts.filter(a => a.planId === pl.id).map(a => ({
    ...a, methodName: store.methods.find(m => m.id === a.methodId)?.name || '电话随访', outcome: a.note
  }))
  planScaleRecords.value = store.scaleRecords.filter(r => r.planId === pl.id)
}

async function loadBaseData() {
  try {
    const [ptR, sgR, plR, mdR, scR, svR] = await Promise.all([
      syncIfConnected(() => backendApi.listPatients()),
      syncIfConnected(() => backendApi.listSurgeries()),
      syncIfConnected(() => backendApi.listPlans()),
      syncIfConnected(() => backendApi.listMethods()),
      syncIfConnected(() => backendApi.listScales()),
      syncIfConnected(() => backendApi.listSurveys()),
    ])
    if (ptR.synced && Array.isArray(ptR.data)) {
      patients.value = ptR.data.map(normalizeBackendPatient)
    }
    const sgMap = new Map()
    if (sgR.synced && Array.isArray(sgR.data)) {
      sgR.data.forEach(s => sgMap.set(s.id, s))
    }
    if (plR.synced && Array.isArray(plR.data)) {
      visiblePlans.value = plR.data.map(pl => normalizeBackendPlan(pl, sgMap))
    } else {
      const visibleIds = new Set(store.visiblePatients.map(p => p.id))
      visiblePlans.value = store.plans.filter(p => visibleIds.has(p.patientId))
    }
    if (mdR.synced && Array.isArray(mdR.data)) {
      methods.value = mdR.data.filter(m => m.status === 1)
      if (methods.value.length && !methods.value.some(m => m.id === execForm.methodId)) {
        execForm.methodId = methods.value[0].id
      }
    }
    if (scR.synced && Array.isArray(scR.data)) {
      scales.value = scR.data.filter(s => s.status === 1).map(s => {
        const rules = safeParseJson(s.rules, { scorable: true })
        return {
          id: s.id, code: s.code, version: s.version, name: s.name,
          scorable: Boolean(rules.scorable),
          desc: rules.note || (rules.scorable ? '按本表维度独立计分，禁止跨表累加' : '定性评估/预警监测表，不算总分'),
          items: safeParseJson(s.items, []),
        }
      })
      if (scales.value.length && !scales.value.some(s => s.id === selectedScaleId.value)) {
        selectedScaleId.value = scales.value[0].id
      }
    }
    if (svR.synced && Array.isArray(svR.data)) {
      surveys.value = svR.data.filter(s => s.status === 1)
      if (surveys.value.length) execForm.autoSurveyId = surveys.value[0].id
    } else {
      surveys.value = store.surveys.filter(s => s.status === '已发布')
      if (surveys.value.length) execForm.autoSurveyId = surveys.value[0].id
    }
  } catch {
    const visibleIds = new Set(store.visiblePatients.map(p => p.id))
    visiblePlans.value = store.plans.filter(p => visibleIds.has(p.patientId))
    surveys.value = store.surveys.filter(s => s.status === '已发布')
  }

  if (route.query.planId && visiblePlans.value.some(p => p.id === Number(route.query.planId))) {
    planId.value = Number(route.query.planId)
  } else if (!visiblePlans.value.some(p => p.id === planId.value) && visiblePlans.value.length) {
    planId.value = visiblePlans.value.find(p => p.state !== '已访')?.id || visiblePlans.value[0].id
  }
  await loadPlanDetail()
}

onMounted(loadBaseData)

async function saveAttemptOnly() {
  submitting.value = true
  try {
    const r = await syncIfConnected(() => backendApi.recordAttempt(planId.value, {
      methodId: execForm.methodId,
      reached: false,
      retryAt: toIsoDateTime(execForm.nextRetryAt),
    }))
    if (r.synced) {
      ElMessage.warning('已保存未接通联系记录至 MySQL，任务仍保持待执行状态')
      await loadPlanDetail()
      return
    }
  } catch (e) {
    ElMessage.error(e.message || '保存联系记录失败')
    return
  } finally {
    submitting.value = false
  }
  store.attempts.unshift({
    id: Date.now(), planId: planId.value, staffId: store.session.staffId || 2,
    methodId: execForm.methodId, reached: false, contactAt: formatDateTime(new Date().toISOString()),
    nextRetryAt: execForm.nextRetryAt, note: `未接通，安排重试：${execForm.nextRetryAt}`
  })
  ElMessage.warning('已保存未接通联系记录')
  await loadPlanDetail()
}

async function submitResult() {
  if (!execForm.process.trim() || !execForm.conclusion.trim()) {
    ElMessage.warning('请填写随访过程和结论')
    return
  }
  const isMakeup = curPlan.value?.state === '逾期'
  if (isMakeup && !execForm.makeupReason.trim()) {
    ElMessage.warning('逾期补录必须填写补录原因')
    return
  }
  submitting.value = true
  try {
    // 若当前任务尚未有已接通的联系记录，则先自动登记一条已接通联系记录再提交结果
    const existingReached = planAttempts.value.find(a => a.reached)
    let attemptId = existingReached?.id
    if (!attemptId) {
      const attR = await syncIfConnected(() => backendApi.recordAttempt(planId.value, {
        methodId: execForm.methodId,
        reached: true,
        retryAt: null,
      }))
      if (attR.synced && attR.data) attemptId = attR.data.id
    }
    if (attemptId) {
      const resR = await syncIfConnected(() => backendApi.submitResult(attemptId, {
        process: execForm.process.trim(),
        outcome: execForm.conclusion.trim(),
        lateReason: isMakeup ? execForm.makeupReason.trim() : null,
      }))
      if (resR.synced) {
        let extraMsg = ''
        if (execForm.autoDispatchSurvey && execForm.autoSurveyId) {
          try {
            await backendApi.dispatchSurvey(execForm.autoSurveyId, planId.value)
            extraMsg = '，并已自动推送满意度问卷至患者 H5'
          } catch {}
        }
        ElMessage.success((isMakeup ? '逾期补录已落库' : '随访结果已落库') + extraMsg)
        execForm.process = ''
        execForm.conclusion = ''
        execForm.makeupReason = ''
        await loadBaseData()
        return
      }
    }
  } catch (e) {
    ElMessage.error(e.message || '提交随访结果失败')
    return
  } finally {
    submitting.value = false
  }

  // 离线兜底
  const attId = Date.now()
  store.attempts.unshift({ id: attId, planId: planId.value, staffId: store.session.staffId || 2, methodId: execForm.methodId, reached: true, contactAt: formatDateTime(new Date().toISOString()), nextRetryAt: '', note: execForm.conclusion })
  store.results.unshift({ id: attId + 1, planId: planId.value, attemptId: attId, staffId: store.session.staffId || 2, isMakeup, makeupReason: execForm.makeupReason, process: execForm.process, conclusion: execForm.conclusion, scaleRecordIds: [], submittedAt: formatDateTime(new Date().toISOString()) })
  if (curPlan.value) curPlan.value.state = '已访'
  ElMessage.success('随访结果已提交！')
  execForm.process = ''
  execForm.conclusion = ''
  await loadPlanDetail()
}

async function saveScaleRecord() {
  if (!scaleReason.value.trim()) { ElMessage.warning('选表理由为必填项'); return }
  const sc = curScale.value
  if (!sc) return
  submitting.value = true
  try {
    let attemptId = planAttempts.value.find(a => a.reached)?.id
    if (!attemptId) {
      const attR = await syncIfConnected(() => backendApi.recordAttempt(planId.value, {
        methodId: execForm.methodId || 2,
        reached: true,
        retryAt: null,
      }))
      if (attR.synced && attR.data) attemptId = attR.data.id
    }
    if (attemptId) {
      const r = await syncIfConnected(() => backendApi.saveScaleRecord({
        attemptId,
        scaleId: sc.id,
        reason: scaleReason.value.trim(),
        answersJson: JSON.stringify(scaleAns),
      }))
      if (r.synced) {
        ElMessage.success(`《${sc.name}》记录已保存，可继续添加或返回执行随访提交结论`)
        await loadPlanDetail()
        return
      }
    }
  } catch (e) {
    ElMessage.error(e.message || '保存量表记录失败')
    return
  } finally {
    submitting.value = false
  }
  store.scaleRecords.unshift({
    id: Date.now(), planId: planId.value, patientId: curPlan.value?.patientId || 1,
    scaleId: sc.id, scaleCode: sc.code, scaleName: sc.name, version: sc.version, scorable: sc.scorable,
    reason: scaleReason.value.trim(), dimScores: { ...liveDimScores.value }, recordedAt: formatDateTime(new Date().toISOString())
  })
  ElMessage.success(`已保存《${sc.name}》记录`)
  await loadPlanDetail()
}

async function removeScaleRecord(sr) {
  if (curPlan.value?.state === '已访') {
    ElMessage.warning('该随访任务已提交完成，不可取消量表记录')
    return
  }
  try {
    const r = await syncIfConnected(() => backendApi.deleteScaleRecord(sr.id))
    if (r.synced) {
      ElMessage.success(`已取消关联量表《${sr.scaleName}》`)
      await loadPlanDetail()
      return
    }
  } catch (e) {
    ElMessage.error(e.message || '取消量表记录失败')
    return
  }
  store.scaleRecords = store.scaleRecords.filter(x => x.id !== sr.id)
  store.persist()
  ElMessage.success(`已取消关联量表《${sr.scaleName}》`)
  await loadPlanDetail()
}
</script>
