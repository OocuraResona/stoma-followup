<template>
  <div>
    <div class="h5-card" style="background:linear-gradient(135deg,#1f4e79,#087b76);color:#fff;border:none;">
      <div style="font-size:16px;font-weight:700;">{{ patient?.name || store.session.displayName }}，您好！</div>
      <div style="font-size:12px;opacity:0.9;margin-top:4px;">
        档案号：{{ patient?.fileNo || '-' }} ｜ 主管医护：{{ nurseName }}
      </div>
    </div>

    <div class="h5-card">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
        <strong style="color:#173a5e;">近期随访任务（P-03）</strong>
        <van-button size="mini" type="primary" plain @click="router.push('/patient/followups')">全部 5 次</van-button>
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
        <van-grid-item icon="scan" text="扫码绑定" @click="router.push('/scan-bind')" />
      </van-grid>
    </div>

    <div class="h5-card">
      <strong style="color:#173a5e;display:block;margin-bottom:8px;">站内提醒（IF-07）</strong>
      <div v-for="n in myNotices" :key="n.id" style="font-size:12.5px;padding:6px 0;border-bottom:1px solid #f0f4f8;">
        <van-tag plain type="primary" style="margin-right:6px;">{{ n.type }}</van-tag>
        <span>{{ n.content }}</span>
        <div style="font-size:11px;color:#8a9eb2;margin-top:2px;">{{ n.createdAt }}</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { useAppStore } from '../../stores/appStore'

const router = useRouter()
const store = useAppStore()
const patient = computed(() => store.currentPatient)
const nurseName = computed(() => {
  if (!patient.value) return '未绑定'
  const b = store.getActiveBinding(patient.value.id)
  return b ? store.getStaffName(b.staffId) : '待绑定'
})
const duePlans = computed(() =>
  store.plans.filter(p => p.patientId === store.session.patientId && p.state !== '已访').slice(0, 3)
)
const myNotices = computed(() =>
  store.notices.filter(n => n.userId === store.session.userId)
)
</script>
