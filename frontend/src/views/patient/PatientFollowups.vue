<template>
  <div>
    <div class="h5-card">
      <strong style="color:#173a5e;">我的随访计划（P-04 · 基准 D0/+7/+30/+90/+180）</strong>
      <div style="font-size:12px;color:#5b7085;margin-top:4px;">按出院日自动排期，暂停时不发送提醒，点击任务查看医护随访结论。</div>
    </div>

    <van-empty v-if="myPlans.length === 0" description="主管医护尚未为您生成随访计划" />

    <div v-for="pl in myPlans" :key="pl.id" class="h5-card" @click="selected = pl" style="cursor:pointer;">
      <div style="display:flex;justify-content:space-between;align-items:center;">
        <b style="color:#173a5e;">{{ pl.label }}</b>
        <van-tag :type="tagType(pl.state)">{{ pl.state }}</van-tag>
      </div>
      <div style="font-size:12.5px;color:#4a6075;margin-top:6px;">
        原计划日期：<b>{{ pl.planDate }}</b> ｜ 负责医护：{{ primaryNurseName || store.getStaffName(pl.staffId) }}
      </div>
      <div v-if="pl.adjustReason" style="font-size:11.5px;color:#b9770e;margin-top:4px;">
        排期说明：{{ pl.adjustReason }}
      </div>
    </div>

    <van-popup v-model:show="showPopup" position="bottom" round style="padding:18px;">
      <div v-if="selected">
        <h3 style="margin:0 0 10px;color:#173a5e;">{{ selected.label }}</h3>
        <van-cell-group inset>
          <van-cell title="原计划日期" :value="selected.planDate" />
          <van-cell title="当前状态" :value="selected.state" />
          <van-cell title="随访方式" :value="planRecord(selected.id)?.methodName || '-'" />
          <van-cell title="随访结论" :value="planRecord(selected.id)?.outcome || '待医护执行并提交结果'" />
          <van-cell v-if="planRecord(selected.id)?.process" title="随访过程" :label="planRecord(selected.id)?.process" />
        </van-cell-group>
        <van-button type="primary" block style="margin-top:14px;" @click="selected = null">我知道了</van-button>
      </div>
    </van-popup>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useAppStore } from '../../stores/appStore'
import { backendApi, syncIfConnected } from '../../api/client'
import { normalizeBackendPlan } from '../../api/dataHelpers'

const store = useAppStore()
const selected = ref(null)
const showPopup = computed({ get: () => !!selected.value, set: (v) => { if (!v) selected.value = null } })
const myPlans = ref([])
const records = ref([])
const primaryNurseName = ref('')

function planRecord(planId) {
  const real = records.value.find(r => r.planId === planId && r.outcome)
  if (real) return real
  const local = store.results.find(r => r.planId === planId)
  return local ? { methodName: '电话随访', outcome: local.conclusion, process: local.process } : null
}
function tagType(st) {
  if (st === '已访') return 'success'
  if (st === '逾期') return 'danger'
  if (st === '到期') return 'warning'
  return 'primary'
}

async function loadData() {
  const pid = store.session.patientId
  if (pid) {
    try {
      const r = await syncIfConnected(() => backendApi.getPatientArchive(pid))
      if (r.synced && r.data) {
        primaryNurseName.value = r.data.primaryNurseName || ''
        myPlans.value = (r.data.plans || []).map(pl => normalizeBackendPlan(pl))
        records.value = r.data.followupRecords || []
        return
      }
    } catch {}
  }
  myPlans.value = store.plans.filter(p => p.patientId === pid)
}

onMounted(loadData)
</script>
