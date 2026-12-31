<template>
  <div>
    <div class="h5-card">
      <strong style="color:#173a5e;">随访服务满意度问卷（P-09 · 课次 17-3）</strong>
      <div style="font-size:12px;color:#5b7085;margin-top:4px;">独立于医疗随访量表发放与回收，提交后即时同步至管理端统计（P-38）。</div>
    </div>

    <van-empty v-if="pendingInvs.length === 0" description="暂无待填写的满意度问卷" image-size="56" />

    <div v-for="inv in pendingInvs" :key="inv.id" class="h5-card">
      <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;margin-bottom:4px;">
        <b style="color:#173a5e;flex:1;min-width:0;line-height:1.45;">{{ inv.surveyTitle }}</b>
        <van-tag style="flex-shrink:0;white-space:nowrap;" type="primary">{{ inv.versionLabel }}</van-tag>
      </div>
      <div style="font-size:11.5px;color:#5b7085;margin-bottom:10px;padding-bottom:8px;border-bottom:1px dashed #e2ebf3;">
        对应随访阶段：<b style="color:#087b76;">{{ inv.stageLabel }}</b> ｜ 发放时间：{{ inv.sentAt }}
      </div>

      <div v-for="q in inv.questions" :key="q.qid" style="margin-bottom:14px;">
        <div style="font-size:13px;font-weight:600;margin-bottom:6px;">
          {{ q.qid }}. {{ q.text }} <span v-if="q.required !== false" style="color:#ee0a24;">*</span>
        </div>
        <van-radio-group v-if="q.type === 'single'" v-model="getAnswerBucket(inv.id)[q.qid]">
          <van-radio v-for="op in q.options" :key="op" :name="op" style="margin:5px 0;font-size:13px;">{{ op }}</van-radio>
        </van-radio-group>
        <van-checkbox-group v-else-if="q.type === 'multi'" v-model="getAnswerBucket(inv.id)[q.qid]">
          <van-checkbox v-for="op in q.options" :key="op" :name="op" shape="square" style="margin:5px 0;font-size:13px;">{{ op }}</van-checkbox>
        </van-checkbox-group>
        <van-field v-else v-model="getAnswerBucket(inv.id)[q.qid]" type="textarea" rows="2" placeholder="选填，欢迎提出宝贵建议" />
      </div>

      <van-button type="success" block :loading="submitting" @click="submitSurvey(inv)">提交答卷（IF-18）</van-button>
    </div>

    <div v-if="doneInvs.length > 0" class="h5-card" style="background:#eef8f7;color:#0a5753;font-size:13px;">
      <div style="font-weight:700;margin-bottom:6px;">✓ 您已提交 {{ doneInvs.length }} 份满意度答卷</div>
      <div v-for="d in doneInvs" :key="d.id" style="font-size:12px;color:#3d6b66;padding:3px 0;">
        · {{ d.stageLabel }} · {{ d.surveyTitle }} ({{ d.versionLabel }}) · 提交于 {{ d.submittedAt || d.sentAt }}
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { showSuccessToast, showFailToast } from 'vant'
import { useAppStore } from '../../stores/appStore'
import { backendApi, safeParseJson, syncIfConnected } from '../../api/client'
import { formatDateTime, planOffsetLabel } from '../../api/dataHelpers'

const store = useAppStore()
const submitting = ref(false)
const invitations = ref([])
const answersByInv = reactive({})

function getAnswerBucket(invId) {
  if (!answersByInv[invId]) answersByInv[invId] = {}
  return answersByInv[invId]
}

const pendingInvs = computed(() => invitations.value.filter(i => !i.responded))
const doneInvs = computed(() => invitations.value.filter(i => i.responded))

async function loadData() {
  try {
    const r = await syncIfConnected(() => backendApi.listEnrichedInvitations())
    if (r.synced && Array.isArray(r.data)) {
      invitations.value = r.data.map(inv => {
        const qs = safeParseJson(inv.surveyItems, [])
        const bucket = getAnswerBucket(inv.id)
        qs.forEach(q => {
          if (bucket[q.qid] === undefined) {
            bucket[q.qid] = q.type === 'multi' ? [] : ''
          }
        })
        return {
          ...inv,
          versionLabel: String(inv.surveyVersion || '1').startsWith('v') ? inv.surveyVersion : `v${inv.surveyVersion || 1}`,
          stageLabel: inv.planOffsetDays !== null && inv.planOffsetDays !== undefined
            ? planOffsetLabel(inv.planOffsetDays)
            : `随访计划 #${inv.followupPlanId || inv.id}`,
          questions: qs,
          sentAt: formatDateTime(inv.sentAt),
          submittedAt: formatDateTime(inv.submittedAt),
        }
      })
      return
    }
  } catch {}
  invitations.value = store.invitations
    .filter(i => i.patientId === store.session.patientId)
    .map(i => {
      const sv = store.surveys.find(s => s.id === i.surveyId)
      const qs = sv?.questions || []
      const bucket = getAnswerBucket(i.id)
      qs.forEach(q => { if (bucket[q.qid] === undefined) bucket[q.qid] = q.type === 'multi' ? [] : '' })
      return {
        id: i.id, surveyId: i.surveyId, surveyTitle: sv?.title || '', surveyVersion: sv?.version || '',
        versionLabel: sv?.version || 'v1', stageLabel: `随访计划 #${i.planId || i.id}`,
        questions: qs, responded: i.status === '已回收', sentAt: i.sentAt, submittedAt: '',
      }
    })
}

onMounted(loadData)

async function submitSurvey(inv) {
  const ans = getAnswerBucket(inv.id)
  for (const q of inv.questions) {
    if (q.required !== false && q.type !== 'text') {
      const v = ans[q.qid]
      if (!v || (Array.isArray(v) && v.length === 0)) {
        showFailToast(`请完成必答题：${q.qid}`)
        return
      }
    }
  }
  submitting.value = true
  try {
    const r = await syncIfConnected(() => backendApi.respondSurvey(inv.id, JSON.stringify(ans)))
    if (r.synced) {
      showSuccessToast('满意度答卷已落库提交，感谢您的反馈！')
      await loadData()
      return
    }
  } catch (e) {
    showFailToast(e.message || '提交答卷失败')
    return
  } finally {
    submitting.value = false
  }
  const localInv = store.invitations.find(x => x.id === inv.id)
  if (localInv) localInv.status = '已回收'
  store.responses.push({ id: Date.now(), invitationId: inv.id, surveyId: inv.surveyId, patientId: store.session.patientId, answers: JSON.parse(JSON.stringify(ans)), submittedAt: formatDateTime(new Date().toISOString()) })
  showSuccessToast('满意度答卷已提交！')
  await loadData()
}
</script>
