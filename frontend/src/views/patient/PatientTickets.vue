<template>
  <div>
    <div class="h5-card">
      <strong style="color:#173a5e;">提交人工咨询工单（P-07 · IF-13）</strong>
      <div style="font-size:12px;color:#5b7085;margin:4px 0 8px;">工单将直达您的主管医护，超过 24 小时未受理将自动提醒科室负责人转派。</div>
      <van-field v-model="content" rows="3" autosize type="textarea" placeholder="请详细描述造口情况、持续时间及不适表现..." />
      <van-button type="primary" block size="small" style="margin-top:10px;" @click="submitTicket">提交人工咨询</van-button>
    </div>

    <div class="h5-card" v-for="tk in myTickets" :key="tk.id">
      <div style="display:flex;justify-content:space-between;align-items:center;">
        <b>工单 #{{ tk.id }} · {{ store.getStaffName(tk.staffId) }}</b>
        <div style="display:flex;gap:4px;align-items:center;">
          <van-tag v-if="tk.isEmergency" type="danger">急症高危</van-tag>
          <van-tag :type="tk.state === '已结束' ? 'default' : tk.state === '已答复' ? 'success' : 'warning'">{{ tk.state }}</van-tag>
        </div>
      </div>
      <div style="font-size:13px;margin:8px 0;color:#1d2d3e;">{{ tk.content }}</div>
      <div v-if="tk.reply" style="background:#eef7f6;padding:8px 10px;border-radius:8px;font-size:12.5px;color:#0a5753;">
        <b>医护回复：</b>{{ tk.reply }}
        <div v-if="tk.repliedAt" style="font-size:11px;color:#5b7085;margin-top:3px;">回复时间：{{ tk.repliedAt }}</div>
      </div>
      <div style="font-size:11px;color:#8a9eb2;margin-top:6px;">提交时间：{{ tk.createdAt }}</div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { showSuccessToast, showToast } from 'vant'
import { useAppStore } from '../../stores/appStore'
import { backendApi, syncIfConnected } from '../../api/client'

const route = useRoute()
const store = useAppStore()
const content = ref(route.query.prefill ? `【急症/转人工咨询】${route.query.prefill}` : '')

const stMap = { 0: '待受理', 1: '已受理', 2: '已答复', 3: '已结束' }

const myTickets = computed(() =>
  store.tickets
    .filter(t => t.patientId === store.session.patientId)
    .map(t => ({ ...t, isEmergency: String(t.content || '').startsWith('【急症高危') }))
    .sort((a, b) => Number(b.isEmergency) - Number(a.isEmergency) || b.id - a.id)
)

async function loadTickets() {
  try {
    const r = await syncIfConnected(() => backendApi.listTickets())
    if (r.synced && Array.isArray(r.data)) {
      store.tickets = r.data.map(t => ({
        id: t.id,
        patientId: t.patientId,
        staffId: t.staffId,
        questionId: t.questionId,
        content: t.content,
        state: stMap[t.state] || '待受理',
        reply: t.reply || '',
        repliedAt: String(t.repliedAt || '').replace('T', ' ').slice(0, 16),
        transferLog: [],
        createdAt: String(t.createdAt || '').replace('T', ' ').slice(0, 16),
      }))
    }
  } catch {}
}

onMounted(loadTickets)

async function submitTicket() {
  if (!content.value.trim()) { showToast('请填写咨询内容'); return }
  const text = content.value.trim()
  try {
    const r = await syncIfConnected(() => backendApi.createTicket({ content: text }))
    if (r.synced && r.data) {
      content.value = ''
      await loadTickets()
      showSuccessToast(`已提交至主管医护待办队列（工单 #${r.data.id}）`)
      return
    }
  } catch (e) {
    showToast(e.message || '提交人工咨询失败')
    return
  }

  const b = store.getActiveBinding(store.session.patientId)
  const d = new Date()
  const p2 = (n) => String(n).padStart(2, '0')
  const ts = `${d.getFullYear()}-${p2(d.getMonth() + 1)}-${p2(d.getDate())} ${p2(d.getHours())}:${p2(d.getMinutes())}`
  const id = Math.max(0, ...store.tickets.map(x => x.id)) + 1
  store.tickets.unshift({
    id, patientId: store.session.patientId, staffId: b ? b.staffId : 2, questionId: null,
    content: text, state: '待受理', reply: '', acceptedAt: '', repliedAt: '', closedAt: '', transferLog: [], createdAt: ts, timeoutAlert: false
  })
  store.logAudit('提交人工咨询工单', `工单 #${id}`)
  content.value = ''
  showSuccessToast('已提交至主管医护待办队列')
}
</script>
