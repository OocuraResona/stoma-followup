<template>
  <div>
    <div class="h5-card">
      <strong style="color:#173a5e;">科室公益康复活动（P-08 · 课次 17-2）</strong>
      <div style="font-size:12px;color:#5b7085;margin-top:4px;">支持查看活动详情与成果展示、实时防超额报名，截止前可取消报名并释放名额（IF-16 / IF-75）。</div>
    </div>

    <van-empty v-if="activities.length === 0" description="暂无科室公益活动" image-size="56" />

    <div v-for="act in activities" :key="act.id" class="h5-card">
      <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;">
        <b style="color:#173a5e;flex:1;min-width:0;line-height:1.45;">{{ act.title }}</b>
        <van-tag style="flex-shrink:0;white-space:nowrap;" :type="act.mySigned ? 'success' : act.summary ? 'default' : 'primary'">
          {{ act.mySigned ? (act.myAttended ? '已签到' : '已报名') : act.summary ? '成果已发布' : '报名中' }}
        </van-tag>
      </div>
      <div style="font-size:12px;color:#4a6075;margin:6px 0;line-height:1.6;">
        <div>📍 地点：{{ act.location }}</div>
        <div>🕒 计划时间：{{ act.startsAt }}</div>
        <div>⏳ 报名截止：{{ act.signupDeadline }}</div>
        <div>👥 剩余名额：<b>{{ act.remainingSlots }}</b> / {{ act.capacity }}（已报 {{ act.signedCount }} 人）</div>
      </div>
      <div style="display:flex;gap:8px;margin-top:8px;">
        <van-button size="small" plain type="primary" @click="detailAct = act">详情/成果</van-button>
        <van-button v-if="!act.mySigned" type="primary" style="flex:1;" size="small" :disabled="act.remainingSlots <= 0" @click="enroll(act)">
          {{ act.remainingSlots > 0 ? '立即报名（IF-16）' : '名额已满' }}
        </van-button>
        <van-button v-else type="warning" plain style="flex:1;" size="small" @click="cancelEnroll(act)">
          取消报名并释放名额
        </van-button>
      </div>
    </div>

    <van-popup v-model:show="showDetail" position="bottom" round style="padding:18px;max-height:75vh;overflow:auto;">
      <div v-if="detailAct">
        <h3 style="margin:0 0 10px;color:#173a5e;">{{ detailAct.title }}</h3>
        <van-cell-group inset>
          <van-cell title="活动地点" :value="detailAct.location" />
          <van-cell title="活动时间" :value="detailAct.startsAt" />
          <van-cell title="报名截止" :value="detailAct.signupDeadline" />
          <van-cell title="报名进度" :value="`${detailAct.signedCount} / ${detailAct.capacity} 人`" />
          <van-cell title="我的状态" :value="detailAct.mySigned ? (detailAct.myAttended ? '已报名并签到' : '已报名') : '未报名'" />
        </van-cell-group>
        <div v-if="detailAct.summary" style="margin-top:12px;background:#eef7f6;padding:12px;border-radius:8px;font-size:13px;color:#0a5753;line-height:1.65;">
          <b>🏆 活动成果展示：</b>
          <div style="margin-top:4px;">{{ detailAct.summary }}</div>
        </div>
        <van-button type="primary" block style="margin-top:14px;" @click="detailAct = null">关闭</van-button>
      </div>
    </van-popup>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { showSuccessToast, showFailToast } from 'vant'
import { useAppStore } from '../../stores/appStore'
import { backendApi, syncIfConnected } from '../../api/client'
import { formatDateTime } from '../../api/dataHelpers'

const store = useAppStore()
const activities = ref([])
const detailAct = ref(null)
const showDetail = computed({ get: () => !!detailAct.value, set: (v) => { if (!v) detailAct.value = null } })

async function loadData() {
  try {
    const r = await syncIfConnected(() => backendApi.listActivities())
    if (r.synced && Array.isArray(r.data)) {
      activities.value = r.data.map(item => {
        const a = item.activity || item
        return {
          id: a.id,
          title: a.title,
          location: a.location,
          startsAt: formatDateTime(a.startsAt),
          signupDeadline: formatDateTime(a.signupDeadline),
          capacity: a.capacity,
          summary: a.summary || '',
          signedCount: Number(item.signedCount || 0),
          remainingSlots: Number(item.remainingSlots ?? a.capacity),
          mySigned: Boolean(item.mySigned),
          myAttended: Boolean(item.myAttended),
        }
      })
      return
    }
  } catch {}
  activities.value = store.activities.map(a => {
    const used = store.registrations.filter(r => r.activityId === a.id && r.status === 1).length
    const my = store.registrations.find(r => r.activityId === a.id && r.patientId === store.session.patientId && r.status === 1)
    return {
      ...a, signedCount: used, remainingSlots: Math.max(0, a.capacity - used),
      mySigned: Boolean(my), myAttended: Boolean(my?.attended), summary: a.summary || '',
    }
  })
}

onMounted(loadData)

async function enroll(act) {
  try {
    const r = await syncIfConnected(() => backendApi.signupActivity(act.id))
    if (r.synced) {
      showSuccessToast('报名成功！已同步至个人中心「我的活动」')
      await loadData()
      return
    }
  } catch (e) {
    showFailToast(e.message || '报名失败')
    return
  }
  if (act.remainingSlots <= 0) { showFailToast('活动名额已满'); return }
  store.registrations.push({ id: Date.now(), activityId: act.id, patientId: store.session.patientId, status: 1, attended: false })
  showSuccessToast('报名成功！')
  await loadData()
}

async function cancelEnroll(act) {
  try {
    const r = await syncIfConnected(() => backendApi.cancelActivity(act.id))
    if (r.synced) {
      showSuccessToast('已取消报名并释放 1 个名额')
      await loadData()
      return
    }
  } catch (e) {
    showFailToast(e.message || '取消报名失败')
    return
  }
  const reg = store.registrations.find(r => r.activityId === act.id && r.patientId === store.session.patientId && r.status === 1)
  if (reg) reg.status = 0
  showSuccessToast('已取消报名')
  await loadData()
}
</script>
