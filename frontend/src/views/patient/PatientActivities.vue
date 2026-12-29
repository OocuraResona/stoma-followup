<template>
  <div>
    <div class="h5-card">
      <strong style="color:#173a5e;">科室公益康复活动（P-08）</strong>
      <div style="font-size:12px;color:#5b7085;margin-top:4px;">报名实时校验剩余名额，截止前可取消报名并释放名额（IF-16 / IF-75）。</div>
    </div>

    <div v-for="act in store.activities" :key="act.id" class="h5-card">
      <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:6px;">
        <b style="color:#173a5e;">{{ act.title }}</b>
        <van-tag :type="myReg(act.id) ? 'success' : 'primary'">{{ myReg(act.id) ? '已报名' : act.status }}</van-tag>
      </div>
      <div style="font-size:12px;color:#4a6075;margin:6px 0;line-height:1.6;">
        <div>📍 地点：{{ act.location }}</div>
        <div>🕒 计划时间：{{ act.startsAt }}</div>
        <div>⏳ 报名截止：{{ act.signupDeadline }}</div>
        <div>👥 剩余名额：<b>{{ remaining(act) }}</b> / {{ act.capacity }}</div>
      </div>
      <div style="display:flex;gap:8px;margin-top:8px;">
        <van-button v-if="!myReg(act.id)" type="primary" block size="small" :disabled="remaining(act) <= 0" @click="enroll(act)">
          {{ remaining(act) > 0 ? '立即报名（IF-16）' : '名额已满' }}
        </van-button>
        <van-button v-else type="warning" plain block size="small" @click="cancelEnroll(act)">
          取消报名并释放名额（IF-75）
        </van-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { showSuccessToast, showFailToast } from 'vant'
import { useAppStore } from '../../stores/appStore'

const store = useAppStore()

function remaining(act) {
  const used = store.registrations.filter(r => r.activityId === act.id && r.status === 1).length
  return Math.max(0, act.capacity - used)
}
function myReg(actId) {
  return store.registrations.find(r => r.activityId === actId && r.patientId === store.session.patientId && r.status === 1)
}
function enroll(act) {
  if (remaining(act) <= 0) { showFailToast('活动名额已满'); return }
  const old = store.registrations.find(r => r.activityId === act.id && r.patientId === store.session.patientId)
  if (old) old.status = 1
  else store.registrations.push({ id: Date.now(), activityId: act.id, patientId: store.session.patientId, status: 1, attended: false, createdAt: '2026-12-29 10:50' })
  store.logAudit('患者报名公益活动', act.title)
  showSuccessToast('报名成功！')
}
function cancelEnroll(act) {
  const r = myReg(act.id)
  if (r) {
    r.status = 0
    store.logAudit('患者取消活动报名', act.title)
    showSuccessToast('已取消报名并释放 1 个名额')
  }
}
</script>
