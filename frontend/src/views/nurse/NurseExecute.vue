<template>
  <div>
    <div class="page-card" style="padding:12px 18px;">
      <div style="display:flex;align-items:center;justify-content:space-between;flex-wrap:wrap;gap:10px;">
        <div style="display:flex;align-items:center;gap:10px;">
          <b>当前随访任务：</b>
          <el-select v-model="planId" size="small" style="width:320px;">
            <el-option v-for="pl in visiblePlans" :key="pl.id" :label="`${store.getPatientById(pl.patientId)?.name} · ${pl.label} (${pl.planDate} / ${pl.state})`" :value="pl.id" />
          </el-select>
        </div>
        <el-button-group size="small">
          <el-button :type="tab === 'execute' ? 'primary' : 'default'" @click="router.push({ path: '/nurse/execute', query: { planId } })">P-19 执行随访</el-button>
          <el-button :type="tab === 'scales' ? 'primary' : 'default'" @click="router.push({ path: '/nurse/scales', query: { planId } })">P-20 填写多份量表</el-button>
        </el-button-group>
      </div>
    </div>

    <!-- P-19 执行随访 / 逾期补录 -->
    <div v-if="tab === 'execute'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>执行随访与逾期补录 <el-tag size="small">P-19 · IF-34 / IF-35 / IF-73</el-tag></h2>
          <p>未接通仅记联系记录并设重试；已接通可挂接多份已保存量表后提交结果；逾期补录必填原因且原计划日不变</p>
        </div>
        <el-tag v-if="curPlan" :type="curPlan.state === '逾期' ? 'danger' : curPlan.state === '已访' ? 'success' : 'warning'">
          当前状态：{{ curPlan.state }} ｜ 原计划日：{{ curPlan.planDate }}
        </el-tag>
      </div>

      <el-form :model="execForm" label-width="115px" style="max-width:780px;">
        <el-form-item label="实际随访方式">
          <el-radio-group v-model="execForm.methodId">
            <el-radio v-for="m in store.methods.filter(x => x.status === 1)" :key="m.id" :value="m.id">{{ m.name }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="联系结果">
          <el-radio-group v-model="execForm.reached">
            <el-radio :value="true">已接通（提交正式结果）</el-radio>
            <el-radio :value="false">未接通（仅存联系记录并重试）</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="!execForm.reached" label="计划重试时间">
          <el-input v-model="execForm.nextRetryAt" placeholder="如：2026-12-30 15:00" />
        </el-form-item>
        <template v-else>
          <el-form-item label="已关联量表记录">
            <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
              <el-tag v-for="sr in planScaleRecords" :key="sr.id" type="success">{{ sr.scaleName }} (v{{ sr.version }})</el-tag>
              <span v-if="planScaleRecords.length === 0" style="color:#8a9eb2;font-size:12.5px;">尚未填写量表</span>
              <el-button size="small" type="primary" plain @click="router.push({ path: '/nurse/scales', query: { planId } })">去 P-20 添加量表</el-button>
            </div>
          </el-form-item>
          <el-form-item v-if="curPlan?.state === '逾期'" label="逾期补录原因" required>
            <el-input v-model="execForm.makeupReason" placeholder="必填：如患者出差未接电话，今日补访完成（原计划日不变）" />
          </el-form-item>
          <el-form-item label="随访过程" required>
            <el-input v-model="execForm.process" type="textarea" rows="2" placeholder="记录造口护理核查、饮食睡眠指导等过程" />
          </el-form-item>
          <el-form-item label="随访结论" required>
            <el-input v-model="execForm.conclusion" type="textarea" rows="2" placeholder="记录评估结论及后续指导方案" />
          </el-form-item>
        </template>
        <el-form-item>
          <el-button v-if="!execForm.reached" type="warning" @click="saveAttemptOnly">仅保存未接通记录（IF-34）</el-button>
          <el-button v-else type="primary" @click="submitResult">
            {{ curPlan?.state === '逾期' ? '提交逾期补录结果（IF-73）' : '提交随访结果（IF-35）' }}
          </el-button>
        </el-form-item>
      </el-form>

      <el-divider>本任务联系留痕（t_attempt）</el-divider>
      <el-table :data="planAttempts" border size="small">
        <el-table-column prop="contactAt" label="联系时间" width="150" />
        <el-table-column label="方式" width="120">
          <template #default="{ row }">{{ store.methods.find(m => m.id === row.methodId)?.name }}</template>
        </el-table-column>
        <el-table-column label="是否接通" width="95">
          <template #default="{ row }"><el-tag :type="row.reached ? 'success' : 'danger'">{{ row.reached ? '已接通' : '未接通' }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="note" label="记录备注 / 下次重试" />
      </el-table>
    </div>

    <!-- P-20 填写量表（真实 01–05 临床造口量表，分表分维度独立计分，禁止跨表累加！） -->
    <div v-else class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>填写随访量表 <el-tag size="small">P-20 · IF-36 / IF-37</el-tag></h2>
          <p>一次随访可挂接多份独立量表；须填写选表理由；各表分维度独立计分，01/05 定性表不算分且严禁跨表累加</p>
        </div>
        <el-select v-model="selectedScaleId" size="small" style="width:310px;">
          <el-option v-for="sc in store.scales" :key="sc.id" :label="`${sc.name} (v${sc.version})`" :value="sc.id" />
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
                  <el-radio-button v-for="n in (row.max + 1)" :key="n - 1" :value="n - 1">{{ n - 1 }}</el-radio-button>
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
            <el-button type="primary" style="width:100%;margin-top:14px;" @click="saveScaleRecord">保存本份量表记录（IF-37）</el-button>
          </div>
        </el-col>
      </el-row>

      <el-divider>本随访任务已保存量表（可填多份）</el-divider>
      <el-table :data="planScaleRecords" border size="small">
        <el-table-column prop="scaleName" label="量表名称" />
        <el-table-column prop="version" label="版本" width="70"><template #default="{ row }">v{{ row.version }}</template></el-table-column>
        <el-table-column prop="reason" label="选表理由" />
        <el-table-column label="维度计分 / 定性">
          <template #default="{ row }">
            <span v-if="!row.scorable">定性记录（不算分）</span>
            <span v-else>{{ Object.entries(row.dimScores).map(([k, v]) => `${k}:${v}分`).join('；') }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="recordedAt" label="保存时间" width="145" />
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAppStore } from '../../stores/appStore'

defineProps({ tab: { type: String, default: 'execute' } })
const route = useRoute()
const router = useRouter()
const store = useAppStore()

const visibleIds = computed(() => new Set(store.visiblePatients.map(p => p.id)))
const visiblePlans = computed(() => store.plans.filter(p => visibleIds.value.has(p.patientId)))
const planId = ref(Number(route.query.planId) || visiblePlans.value.find(p => p.state !== '已访')?.id || visiblePlans.value[0]?.id || 1)
const curPlan = computed(() => store.plans.find(p => p.id === planId.value))
const planAttempts = computed(() => store.attempts.filter(a => a.planId === planId.value))
const planScaleRecords = computed(() => store.scaleRecords.filter(r => r.planId === planId.value))

const execForm = reactive({ methodId: 2, reached: true, nextRetryAt: '2026-12-30 15:00', makeupReason: '', process: '', conclusion: '' })

const selectedScaleId = ref(2)
const scaleReason = ref('术后居家期复评造口自我护理能力')
const scaleAns = reactive({})
const curScale = computed(() => store.scales.find(s => s.id === selectedScaleId.value))

watch(curScale, (sc) => {
  if (!sc) return
  sc.items.forEach(it => {
    scaleAns[it.qid] = it.type === 'bool' ? '是' : Math.max(1, Math.floor((it.max || 4) * 0.75))
  })
}, { immediate: true })

const liveDimScores = computed(() => {
  if (!curScale.value || !curScale.value.scorable) return {}
  const map = {}
  curScale.value.items.forEach(it => {
    map[it.dim] = (map[it.dim] || 0) + Number(scaleAns[it.qid] || 0)
  })
  return map
})

function saveAttemptOnly() {
  store.attempts.unshift({
    id: Date.now(), planId: planId.value, staffId: store.session.staffId || 2,
    methodId: execForm.methodId, reached: false, contactAt: '2026-12-29 10:56',
    nextRetryAt: execForm.nextRetryAt, note: `未接通，安排重试：${execForm.nextRetryAt}`
  })
  store.logAudit('保存未接通随访联系', `计划#${planId.value}`)
  ElMessage.warning('已保存未接通联系记录，任务仍保持待执行状态')
}

function submitResult() {
  if (!execForm.process.trim() || !execForm.conclusion.trim()) {
    ElMessage.warning('请填写随访过程和结论')
    return
  }
  const isMakeup = curPlan.value?.state === '逾期'
  if (isMakeup && !execForm.makeupReason.trim()) {
    ElMessage.warning('逾期补录必须填写补录原因')
    return
  }
  const attId = Date.now()
  store.attempts.unshift({
    id: attId, planId: planId.value, staffId: store.session.staffId || 2,
    methodId: execForm.methodId, reached: true, contactAt: '2026-12-29 10:58', nextRetryAt: '', note: isMakeup ? `逾期补录：${execForm.makeupReason}` : '已接通提交结果'
  })
  store.results.unshift({
    id: attId + 1, planId: planId.value, attemptId: attId, staffId: store.session.staffId || 2,
    isMakeup, makeupReason: execForm.makeupReason, process: execForm.process, conclusion: execForm.conclusion,
    scaleRecordIds: planScaleRecords.value.map(x => x.id), submittedAt: '2026-12-29 10:58'
  })
  if (curPlan.value) curPlan.value.state = '已访'
  store.logAudit(isMakeup ? '逾期补录随访结果' : '提交随访结果', `计划#${planId.value}（原计划日 ${curPlan.value?.planDate} 不变）`)
  ElMessage.success(isMakeup ? '逾期补录成功（原计划日已保留不变）' : '随访结果已提交！')
  execForm.process = ''
  execForm.conclusion = ''
  execForm.makeupReason = ''
}

function saveScaleRecord() {
  if (!scaleReason.value.trim()) { ElMessage.warning('选表理由为必填项'); return }
  const sc = curScale.value
  store.scaleRecords.unshift({
    id: Date.now(), planId: planId.value, patientId: curPlan.value?.patientId || 1,
    scaleId: sc.id, scaleCode: sc.code, scaleName: sc.name, version: sc.version, scorable: sc.scorable,
    reason: scaleReason.value.trim(), dimScores: { ...liveDimScores.value }, recordedAt: '2026-12-29 10:59'
  })
  store.logAudit('保存随访量表记录', `计划#${planId.value} / ${sc.name} v${sc.version}`)
  ElMessage.success(`已保存《${sc.name}》记录，可继续添加其他量表或返回 P-19 提交`)
}
</script>
