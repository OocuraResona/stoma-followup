<template>
  <div>
    <div class="h5-card">
      <strong style="color:#173a5e;">随访服务满意度问卷（P-09）</strong>
      <div style="font-size:12px;color:#5b7085;margin-top:4px;">独立于医疗随访量表发放与回收，提交后不影响康复报告生成。</div>
    </div>

    <van-empty v-if="pendingInvs.length === 0" description="暂无待填写的满意度问卷" />

    <div v-for="inv in pendingInvs" :key="inv.id" class="h5-card">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
        <b style="color:#173a5e;">{{ getSurvey(inv.surveyId)?.title }}</b>
        <van-tag type="primary">{{ getSurvey(inv.surveyId)?.version }}</van-tag>
      </div>

      <div v-for="q in getSurvey(inv.surveyId)?.questions" :key="q.qid" style="margin-bottom:14px;">
        <div style="font-size:13px;font-weight:600;margin-bottom:6px;">
          {{ q.qid }}. {{ q.text }} <span v-if="q.required" style="color:#ee0a24;">*</span>
        </div>
        <van-radio-group v-if="q.type === 'single'" v-model="answers[q.qid]">
          <van-radio v-for="op in q.options" :key="op" :name="op" style="margin:5px 0;font-size:13px;">{{ op }}</van-radio>
        </van-radio-group>
        <van-checkbox-group v-else-if="q.type === 'multi'" v-model="answers[q.qid]">
          <van-checkbox v-for="op in q.options" :key="op" :name="op" shape="square" style="margin:5px 0;font-size:13px;">{{ op }}</van-checkbox>
        </van-checkbox-group>
        <van-field v-else v-model="answers[q.qid]" type="textarea" rows="2" placeholder="选填，欢迎提出宝贵建议" />
      </div>

      <van-button type="success" block @click="submitSurvey(inv)">提交答卷（IF-18）</van-button>
    </div>

    <div v-if="doneCount > 0" class="h5-card" style="background:#eef8f7;color:#0a5753;font-size:13px;">
      ✓ 您已提交 {{ doneCount }} 份满意度答卷，感谢您的宝贵反馈！
    </div>
  </div>
</template>

<script setup>
import { reactive, computed } from 'vue'
import { showSuccessToast, showFailToast } from 'vant'
import { useAppStore } from '../../stores/appStore'

const store = useAppStore()
const answers = reactive({ Q1: '', Q2: '', Q3: [], Q4: '' })

const pendingInvs = computed(() =>
  store.invitations.filter(i => i.patientId === store.session.patientId && i.status === '待填写')
)
const doneCount = computed(() =>
  store.responses.filter(r => r.patientId === store.session.patientId).length
)
function getSurvey(sid) {
  return store.surveys.find(s => s.id === sid)
}
function submitSurvey(inv) {
  const s = getSurvey(inv.surveyId)
  for (const q of s.questions) {
    if (q.required) {
      const v = answers[q.qid]
      if (!v || (Array.isArray(v) && v.length === 0)) {
        showFailToast(`请完成必答题：${q.qid}`)
        return
      }
    }
  }
  inv.status = '已回收'
  store.responses.push({ id: Date.now(), invitationId: inv.id, surveyId: inv.surveyId, patientId: inv.patientId, answers: JSON.parse(JSON.stringify(answers)), submittedAt: '2026-12-29 10:55' })
  store.logAudit('患者提交满意度答卷', `${s.title} (${s.version})`)
  showSuccessToast('满意度答卷已提交！')
}
</script>
