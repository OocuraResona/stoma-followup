<template>
  <div class="page-card">
    <div class="page-header-row">
      <div class="page-title-block">
        <h2>人工咨询待办工单 <el-tag size="small">P-21 · IF-14 / IF-39 / IF-40 / IF-74</el-tag></h2>
        <p>支持受理工单、专业答复与确认解决后结束工单；转派后原医护不可继续回复</p>
      </div>
    </div>

    <el-table :data="myTickets" border stripe>
      <el-table-column prop="id" label="工单号" width="75" />
      <el-table-column label="患者 / 家属" width="160">
        <template #default="{ row }">
          <div style="font-weight:600;">{{ getPatient(row.patientId)?.name || ('患者#' + row.patientId) }}</div>
          <div v-if="getPatient(row.patientId)?.familyContact" style="font-size:11.5px;color:#5b7085;">
            {{ getPatient(row.patientId)?.familyContact }}
          </div>
        </template>
      </el-table-column>
      <el-table-column label="患者咨询内容" min-width="240">
        <template #default="{ row }">
          <el-tag v-if="row.isEmergency" type="danger" effect="dark" size="small" style="margin-right:6px;">急症高危</el-tag>
          <span>{{ row.content }}</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="95">
        <template #default="{ row }">
          <el-tag :type="row.state === '已结束' ? 'info' : row.state === '已答复' ? 'success' : row.state === '已受理' ? 'primary' : 'danger'">{{ row.state }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="reply" label="已答复内容" />
      <el-table-column label="操作" width="240">
        <template #default="{ row }">
          <el-button v-if="row.state === '待受理'" size="small" type="primary" @click="accept(row)">受理(IF-39)</el-button>
          <el-button v-if="['已受理','已答复'].includes(row.state)" size="small" type="success" @click="openReply(row)">回复(IF-40)</el-button>
          <el-button v-if="row.state === '已答复'" size="small" type="info" plain @click="closeTicket(row)">结束工单(IF-74)</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="showReply" title="回复患者人工咨询（IF-40）" width="500px">
      <el-input v-model="replyText" type="textarea" rows="4" placeholder="请输入专业造口护理指导意见..." />
      <template #footer>
        <el-button @click="showReply = false">取消</el-button>
        <el-button type="primary" @click="doReply">发送答复</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useAppStore } from '../../stores/appStore'
import { backendApi, syncIfConnected } from '../../api/client'
import { normalizeBackendPatient } from '../../api/dataHelpers'

const store = useAppStore()
const patientMap = ref({})
const myTickets = computed(() =>
  store.tickets
    .filter(t => t.staffId === store.session.staffId)
    .map(t => ({ ...t, isEmergency: String(t.content || '').startsWith('【急症高危') }))
    .sort((a, b) => Number(b.isEmergency) - Number(a.isEmergency) || b.id - a.id)
)
const showReply = ref(false)
const replyText = ref('')
const activeRow = ref(null)

function getPatient(pid) {
  return patientMap.value[pid] || store.getPatientById(pid)
}

async function loadTickets() {
  try {
    const [r, ptR] = await Promise.all([
      syncIfConnected(() => backendApi.listTickets()),
      syncIfConnected(() => backendApi.listPatients()),
    ])
    if (ptR.synced && Array.isArray(ptR.data)) {
      const m = {}
      ptR.data.map(normalizeBackendPatient).forEach(p => { m[p.id] = p })
      patientMap.value = m
    }
    if (r.synced && Array.isArray(r.data)) {
      const stMap = { 0: '待受理', 1: '已受理', 2: '已答复', 3: '已结束' }
      store.tickets = r.data.map(t => ({
        id: t.id,
        patientId: t.patientId,
        staffId: t.staffId,
        questionId: t.questionId,
        content: t.content,
        state: stMap[t.state] || '待受理',
        reply: t.reply || '',
        transferLog: [],
        createdAt: String(t.createdAt || '').replace('T', ' ').slice(0, 16),
      }))
    }
  } catch {}
}

onMounted(loadTickets)

async function accept(row) {
  try {
    await syncIfConnected(() => backendApi.acceptTicket(row.id))
    const target = store.tickets.find(t => t.id === row.id)
    if (target) target.state = '已受理'
    store.logAudit('受理人工咨询工单', `工单 #${row.id}`)
    ElMessage.success('已受理工单')
  } catch (e) { ElMessage.error(e.message) }
}
function openReply(row) {
  activeRow.value = row
  replyText.value = row.reply || '建议先用温水轻拭并保持皮肤干燥，撒少量造口护肤粉后喷涂皮肤保护膜，剪口重新测量比造口大 1–2mm；若 48 小时未缓解请及时造口门诊就诊。'
  showReply.value = true
}
async function doReply() {
  if (!replyText.value.trim()) { ElMessage.warning('请填写回复内容'); return }
  try {
    await syncIfConnected(() => backendApi.replyTicket(activeRow.value.id, replyText.value.trim()))
    const target = store.tickets.find(t => t.id === activeRow.value.id)
    if (target) {
      target.reply = replyText.value.trim()
      target.state = '已答复'
    }
    store.logAudit('回复人工咨询工单', `工单 #${activeRow.value.id}`)
    ElMessage.success('答复已同步至患者端 H5（P-07）')
    showReply.value = false
  } catch (e) { ElMessage.error(e.message) }
}
async function closeTicket(row) {
  try {
    await syncIfConnected(() => backendApi.closeTicket(row.id))
    const target = store.tickets.find(t => t.id === row.id)
    if (target) target.state = '已结束'
    store.logAudit('结束人工咨询工单', `工单 #${row.id}`)
    ElMessage.success('工单已闭环结束')
  } catch (e) { ElMessage.error(e.message) }
}
</script>
