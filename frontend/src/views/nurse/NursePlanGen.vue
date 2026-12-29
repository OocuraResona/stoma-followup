<template>
  <div class="page-card">
    <div class="page-header-row">
      <div class="page-title-block">
        <h2>签发绑定码与生成五次随访计划 <el-tag size="small">P-17 · IF-31 / IF-32 / IF-77</el-tag></h2>
        <p>未绑定患者先签发 24 小时一次性绑定码；绑定并登记手术后，按出院日一键生成 D0/+7/+30/+90/+180 五次计划</p>
      </div>
      <el-select v-model="patientId" size="small" style="width:230px;">
        <el-option v-for="p in store.visiblePatients" :key="p.id" :label="`${p.fileNo} · ${p.name}`" :value="p.id" />
      </el-select>
    </div>

    <el-row :gutter="16" style="margin-bottom:16px;">
      <el-col :span="12">
        <div style="background:#f4f8fc;border:1px solid #d5e2ee;border-radius:8px;padding:14px;">
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <strong style="color:#173a5e;">步骤 1：24 小时一次性绑定码（IF-31）</strong>
            <el-tag :type="activeBind ? 'success' : 'warning'">{{ activeBind ? `已绑定：${store.getStaffName(activeBind.staffId)}` : '待患者扫码绑定' }}</el-tag>
          </div>
          <div style="margin:10px 0;font-size:13px;color:#4a6075;">
            最新有效绑定码：
            <span v-if="latestCode" class="mono-code" style="font-size:15px;font-weight:700;">{{ latestCode.code }}</span>
            <span v-else style="color:#8a9eb2;">暂无未使用绑定码</span>
            <div v-if="latestCode" style="font-size:12px;color:#6b8096;margin-top:4px;">失效时间：{{ latestCode.expiresAt }}（重发将使旧码立即作废）</div>
          </div>
          <div style="display:flex;gap:8px;">
            <el-button type="primary" size="small" @click="doIssueCode">签发新 24h 绑定码</el-button>
            <el-button v-if="latestCode" size="small" plain type="success" @click="router.push('/scan-bind')">去 P-02 模拟患者扫码</el-button>
          </div>
        </div>
      </el-col>

      <el-col :span="12">
        <div style="background:#eef7f6;border:1px solid #b8dcd9;border-radius:8px;padding:14px;">
          <strong style="color:#0a5753;display:block;margin-bottom:8px;">步骤 2：依出院日生成五次随访计划（IF-32）</strong>
          <div v-if="patientSurgeries.length === 0" style="font-size:13px;color:#b9770e;">
            该患者尚未登记手术记录，请先前往 <el-button link type="primary" @click="router.push({ path: '/nurse/surgery', query: { patientId } })">P-15 手术登记</el-button>
          </div>
          <div v-else>
            <div style="display:flex;gap:8px;align-items:center;margin-bottom:10px;">
              <el-select v-model="surgeryId" size="small" style="flex:1;">
                <el-option v-for="s in patientSurgeries" :key="s.id" :label="`手术#${s.id} · ${s.diagnosis} · 出院日 ${s.dischargeDate}`" :value="s.id" />
              </el-select>
              <el-button type="success" size="small" @click="doGenerate">一键生成五次计划</el-button>
            </div>
            <div style="font-size:12px;color:#3c5366;">幂等防重：同一手术重复点击不会生成重复计划；更正出院日请前往 P-15。</div>
          </div>
        </div>
      </el-col>
    </el-row>

    <el-table :data="surgeryPlans" border stripe>
      <el-table-column prop="offsetDays" label="偏移天数" width="95">
        <template #default="{ row }">D0 + {{ row.offsetDays }} 天</template>
      </el-table-column>
      <el-table-column prop="label" label="随访时点" />
      <el-table-column prop="planDate" label="计划日期" width="120" />
      <el-table-column label="状态" width="95">
        <template #default="{ row }">
          <el-tag :type="row.state === '已访' ? 'success' : row.state === '逾期' ? 'danger' : row.state === '到期' ? 'warning' : 'info'">{{ row.state }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="adjustReason" label="排期调整说明" />
      <el-table-column label="操作" width="120">
        <template #default="{ row }">
          <el-button size="small" type="primary" link @click="router.push({ path: '/nurse/execute', query: { planId: row.id } })">去执行(P-19)</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAppStore } from '../../stores/appStore'

const route = useRoute()
const router = useRouter()
const store = useAppStore()
const patientId = ref(Number(route.query.patientId) || store.visiblePatients[0]?.id || 1)
const patientSurgeries = computed(() => store.surgeries.filter(s => s.patientId === patientId.value))
const surgeryId = ref(patientSurgeries.value[0]?.id || null)

watch(patientSurgeries, (list) => {
  surgeryId.value = list[0]?.id || null
}, { immediate: true })

const activeBind = computed(() => store.getActiveBinding(patientId.value))
const latestCode = computed(() => store.bindCodes.find(b => b.patientId === patientId.value && b.status === 1))
const surgeryPlans = computed(() => store.plans.filter(p => p.patientId === patientId.value && (!surgeryId.value || p.surgeryId === surgeryId.value)))

function doIssueCode() {
  const rec = store.issueBindCode(patientId.value)
  ElMessage.success(`已签发 24h 绑定码：${rec.code}（旧码已自动作废）`)
}

function doGenerate() {
  if (!surgeryId.value) { ElMessage.warning('请先选择手术记录'); return }
  const res = store.generateFivePlans(surgeryId.value)
  if (res.ok) ElMessage.success(res.msg)
  else ElMessage.warning(res.msg)
}
</script>
