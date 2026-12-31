<template>
  <div>
    <div class="h5-card" style="background:linear-gradient(135deg,#1f4e79,#087b76);color:#fff;border:none;">
      <div style="display:flex;justify-content:space-between;align-items:center;">
        <div>
          <div style="font-size:16px;font-weight:700;">{{ patient.name || store.session.displayName }}，您好！</div>
          <div style="font-size:12px;opacity:0.9;margin-top:4px;">
            档案号：{{ patient.fileNo || '-' }} ｜ 主管医护：{{ primaryNurseName }}
          </div>
        </div>
        <van-button size="mini" plain style="color:#fff;border-color:rgba(255,255,255,0.6);background:transparent;" @click="router.push('/patient/profile')">
          个人中心
        </van-button>
      </div>
    </div>

    <div v-if="pendingSurveyCount > 0" class="h5-card" style="background:#fff7e6;border-color:#ffd591;cursor:pointer;" @click="router.push('/patient/survey')">
      <div style="display:flex;justify-content:space-between;align-items:center;">
        <span style="font-size:13px;color:#ad6800;font-weight:600;">📋 您有 {{ pendingSurveyCount }} 份待填写的满意度调查问卷</span>
        <van-tag type="warning">去填写</van-tag>
      </div>
    </div>

    <div class="h5-card">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
        <strong style="color:#173a5e;">近期随访任务（P-03）</strong>
        <van-button size="mini" type="primary" plain @click="router.push('/patient/followups')">全部 {{ plans.length }} 次</van-button>
      </div>
      <van-empty v-if="duePlans.length === 0" description="暂无待处理随访任务" image-size="56" />
      <div v-for="pl in duePlans" :key="pl.id" style="padding:8px 0;border-bottom:1px solid #eef3f8;">
        <div style="display:flex;justify-content:space-between;align-items:center;">
          <b>{{ pl.label }}</b>
          <van-tag :type="pl.state === '逾期' ? 'danger' : pl.state === '到期' ? 'warning' : 'primary'">{{ pl.state }}</van-tag>
        </div>
        <div style="font-size:12px;color:#5b7085;margin-top:4px;">原计划日期：{{ pl.planDate }} · 请保持电话或平台畅通</div>
      </div>
    </div>

    <div class="h5-card">
      <strong style="color:#173a5e;display:block;margin-bottom:10px;">居家康复快捷服务</strong>
      <van-grid :column-num="4" :border="false">
        <van-grid-item icon="notes-o" text="我的随访" @click="router.push('/patient/followups')" />
        <van-grid-item icon="description-o" text="宣教资料" @click="router.push('/patient/education')" />
        <van-grid-item icon="chat-o" text="AI 问答" @click="router.push('/patient/ai-qa')" />
        <van-grid-item icon="service-o" text="人工咨询" @click="router.push('/patient/tickets')" />
        <van-grid-item icon="friends-o" text="公益活动" @click="router.push('/patient/activities')" />
        <van-grid-item icon="records-o" text="满意度" @click="router.push('/patient/survey')" />
        <van-grid-item icon="chart-trending-o" text="康复报告" @click="router.push('/patient/report')" />
        <van-grid-item icon="user-o" text="个人中心" @click="router.push('/patient/profile')" />
      </van-grid>
    </div>

    <div class="h5-card">
      <strong style="color:#173a5e;display:block;margin-bottom:8px;">站内提醒（IF-07）</strong>
      <van-empty v-if="notices.length === 0" description="暂无最新提醒" image-size="48" />
      <div v-for="n in notices" :key="n.id" style="font-size:12.5px;padding:6px 0;border-bottom:1px solid #f0f4f8;">
        <van-tag plain type="primary" style="margin-right:6px;">{{ n.type }}</van-tag>
        <span>{{ n.content }}</span>
        <div style="font-size:11px;color:#8a9eb2;margin-top:2px;">{{ n.createdAt }}</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAppStore } from '../../stores/appStore'
import { backendApi, syncIfConnected } from '../../api/client'
import { formatDateTime, normalizeBackendPatient, normalizeBackendPlan } from '../../api/dataHelpers'

const router = useRouter()
const store = useAppStore()

const patient = reactive({ name: store.session.displayName, fileNo: '' })
const primaryNurseName = ref('待绑定')
const plans = ref([])
const notices = ref([])
const pendingSurveyCount = ref(0)

const duePlans = computed(() => plans.value.filter(p => p.state !== '已访').slice(0, 3))

async function loadData() {
  const pid = store.session.patientId
  try {
    const [archR, noticeR, invR] = await Promise.all([
      pid ? syncIfConnected(() => backendApi.getPatientArchive(pid)) : Promise.resolve({ synced: false }),
      syncIfConnected(() => backendApi.listNotices()),
      syncIfConnected(() => backendApi.listEnrichedInvitations()),
    ])
    if (archR.synced && archR.data) {
      const p = normalizeBackendPatient(archR.data.patient)
      Object.assign(patient, p)
      primaryNurseName.value = archR.data.primaryNurseName || '未绑定'
      plans.value = (archR.data.plans || []).map(pl => normalizeBackendPlan(pl))
    } else {
      const lp = store.currentPatient
      if (lp) Object.assign(patient, lp)
      const b = lp ? store.getActiveBinding(lp.id) : null
      primaryNurseName.value = b ? store.getStaffName(b.staffId) : '待绑定'
      plans.value = store.plans.filter(p => p.patientId === pid)
    }
    if (noticeR.synced && Array.isArray(noticeR.data)) {
      notices.value = noticeR.data.slice(0, 6).map(n => ({
        id: n.id,
        type: String(n.eventRef || '').startsWith('EDU_') ? '宣教推送' : String(n.eventRef || '').startsWith('PLAN_') ? '随访提醒' : '站内通知',
        content: n.body,
        createdAt: formatDateTime(n.createdAt),
      }))
    } else {
      notices.value = store.notices.filter(n => n.userId === store.session.userId)
    }
    if (invR.synced && Array.isArray(invR.data)) {
      pendingSurveyCount.value = invR.data.filter(i => !i.responded).length
    } else {
      pendingSurveyCount.value = store.invitations.filter(i => i.patientId === pid && i.status === '待填写').length
    }
  } catch {
    const lp = store.currentPatient
    if (lp) Object.assign(patient, lp)
    plans.value = store.plans.filter(p => p.patientId === pid)
    notices.value = store.notices.filter(n => n.userId === store.session.userId)
  }
}

onMounted(loadData)
</script>
