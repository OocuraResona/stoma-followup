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
        <van-tag :type="tk.state === '已结束' ? 'default' : tk.state === '已答复' ? 'success' : 'warning'">{{ tk.state }}</van-tag>
      </div>
      <div style="font-size:13px;margin:8px 0;color:#1d2d3e;">{{ tk.content }}</div>
      <div v-if="tk.reply" style="background:#eef7f6;padding:8px 10px;border-radius:8px;font-size:12.5px;color:#0a5753;">
        <b>医护回复：</b>{{ tk.reply }}
        <div style="font-size:11px;color:#5b7085;margin-top:3px;">回复时间：{{ tk.repliedAt }}</div>
      </div>
      <div style="font-size:11px;color:#8a9eb2;margin-top:6px;">提交时间：{{ tk.createdAt }}</div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRoute } from 'vue-router'
import { showSuccessToast, showToast } from 'vant'
import { useAppStore } from '../../stores/appStore'

const route = useRoute()
const store = useAppStore()
const content = ref(route.query.prefill ? `【急症/转人工咨询】${route.query.prefill}` : '')

const myTickets = computed(() => store.tickets.filter(t => t.patientId === store.session.patientId))

function submitTicket() {
  if (!content.value.trim()) { showToast('请填写咨询内容'); return }
  const b = store.getActiveBinding(store.session.patientId)
  const d = new Date()
  const p2 = (n) => String(n).padStart(2, '0')
  const ts = `${d.getFullYear()}-${p2(d.getMonth() + 1)}-${p2(d.getDate())} ${p2(d.getHours())}:${p2(d.getMinutes())}`
  const id = Math.max(0, ...store.tickets.map(x => x.id)) + 1
  store.tickets.unshift({
    id, patientId: store.session.patientId, staffId: b ? b.staffId : 2, questionId: null,
    content: content.value.trim(), state: '待受理', reply: '', acceptedAt: '', repliedAt: '', closedAt: '', transferLog: [], createdAt: ts, timeoutAlert: false
  })
  store.logAudit('提交人工咨询工单', `工单 #${id}`)
  content.value = ''
  showSuccessToast('已提交至主管医护待办队列')
}
</script>
