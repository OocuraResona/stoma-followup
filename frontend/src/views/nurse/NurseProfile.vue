<template>
  <div>
    <el-row :gutter="18">
      <!-- 左侧：医护人员基本信息 -->
      <el-col :xs="24" :lg="13" style="margin-bottom:16px;">
        <div class="page-card">
          <div class="page-header-row">
            <div class="page-title-block">
              <h2>医护个人中心 <el-tag size="small">课次 16-4 · 基本信息</el-tag></h2>
              <p>展示本人执业档案、科室归属、主管患者与待办随访概况</p>
            </div>
            <el-tag type="success">单院单科室试点</el-tag>
          </div>

          <el-descriptions :column="2" border>
            <el-descriptions-item label="医护姓名"><b>{{ profile.displayName }}</b></el-descriptions-item>
            <el-descriptions-item label="工号">{{ profile.staffNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="执业职称">{{ profile.title || '随访护师' }}</el-descriptions-item>
            <el-descriptions-item label="所属科室">{{ profile.departmentName }}</el-descriptions-item>
            <el-descriptions-item label="登录账号">{{ profile.username }}</el-descriptions-item>
            <el-descriptions-item label="联系电话">{{ profile.phone || '-' }}</el-descriptions-item>
            <el-descriptions-item label="角色权限">{{ profile.roleName || '随访医护人员' }}</el-descriptions-item>
            <el-descriptions-item label="科室值班电话">{{ profile.departmentPhone }}</el-descriptions-item>
          </el-descriptions>

          <div class="kpi-grid" style="margin-top:16px;margin-bottom:0;">
            <div class="kpi-card">
              <div class="kpi-label">授权可见患者</div>
              <div class="kpi-value">{{ stats.patients }}</div>
            </div>
            <div class="kpi-card warn">
              <div class="kpi-label">待执行随访</div>
              <div class="kpi-value">{{ stats.pendingPlans }}</div>
            </div>
            <div class="kpi-card teal">
              <div class="kpi-label">待办人工咨询</div>
              <div class="kpi-value">{{ stats.openTickets }}</div>
            </div>
          </div>
        </div>
      </el-col>

      <!-- 右侧：我的专属绑定二维码 -->
      <el-col :xs="24" :lg="11" style="margin-bottom:16px;">
        <div class="page-card" style="text-align:center;">
          <div class="page-header-row" style="text-align:left;">
            <div class="page-title-block">
              <h2>我的医患绑定二维码 <el-tag size="small" type="success">IF-31</el-tag></h2>
              <p>患者扫码即可在 P-02 完成医患关系绑定与家属信息登记</p>
            </div>
          </div>

          <div style="display:inline-block;padding:14px;background:#fff;border:1px solid #d5e2ee;border-radius:12px;box-shadow:0 4px 14px rgba(23,58,94,0.08);">
            <svg :width="196" :height="196" viewBox="0 0 21 21" shape-rendering="crispEdges">
              <rect width="21" height="21" fill="#ffffff" />
              <template v-for="(row, rIdx) in qrMatrix" :key="rIdx">
                <template v-for="(cell, cIdx) in row" :key="`${rIdx}-${cIdx}`">
                  <rect v-if="cell" :x="cIdx" :y="rIdx" width="1" height="1" fill="#173a5e" />
                </template>
              </template>
            </svg>
            <div style="font-size:12px;color:#173a5e;font-weight:700;margin-top:8px;">
              {{ profile.displayName }} · {{ profile.title || '肠外科随访医护' }}
            </div>
            <div style="font-size:11px;color:#6b8096;margin-top:2px;">
              载荷：{{ qrPayload }}
            </div>
          </div>

          <div style="margin-top:14px;text-align:left;background:#f4f8fc;padding:12px;border-radius:8px;border:1px solid #dce7f2;">
            <div style="font-size:12.5px;font-weight:600;color:#173a5e;margin-bottom:8px;">为待绑定患者签发 24h 一次性扫码绑定码</div>
            <div style="display:flex;gap:8px;align-items:center;">
              <el-select v-model="selectedPatientId" size="small" style="flex:1;" placeholder="选择患者">
                <el-option v-for="p in patients" :key="p.id" :label="`${p.fileNo} · ${p.name}`" :value="p.id" />
              </el-select>
              <el-button type="primary" size="small" :loading="issuing" @click="issueCode">生成绑定码</el-button>
            </div>
            <div v-if="latestBindCode" style="margin-top:10px;font-size:12.5px;color:#0a5753;">
              最新有效码：<span class="mono-code" style="font-weight:700;font-size:14px;">{{ latestBindCode.code }}</span>
              <span style="margin-left:8px;color:#6b8096;">有效期至 {{ latestBindCode.expiresAt }}</span>
              <el-button size="small" link type="success" @click="router.push('/scan-bind')">去 P-02 体验扫码</el-button>
            </div>
          </div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAppStore } from '../../stores/appStore'
import { backendApi, syncIfConnected } from '../../api/client'
import { buildQrMatrix, formatDateTime, normalizeBackendPatient } from '../../api/dataHelpers'

const router = useRouter()
const store = useAppStore()

const profile = reactive({
  displayName: store.session.displayName || '王琳',
  username: store.session.username || 'nurse_wang',
  staffNo: 'CY1002',
  title: '主管护师',
  phone: '13883001002',
  roleName: store.session.roleName || '随访医护人员',
  departmentName: '重医附一院肠外科',
  departmentPhone: '023-89012288',
})

const patients = ref([])
const selectedPatientId = ref(null)
const latestBindCode = ref(null)
const issuing = ref(false)
const stats = reactive({ patients: 0, pendingPlans: 0, openTickets: 0 })

const qrPayload = computed(() =>
  latestBindCode.value
    ? `STOMA-BIND:${profile.staffNo}:${latestBindCode.value.code}`
    : `STOMA-STAFF:${profile.staffNo || profile.username}`
)
const qrMatrix = computed(() => buildQrMatrix(qrPayload.value))

async function loadData() {
  try {
    const [pr, ptRes, plRes, tkRes] = await Promise.all([
      syncIfConnected(() => backendApi.profile()),
      syncIfConnected(() => backendApi.listPatients()),
      syncIfConnected(() => backendApi.listPlans()),
      syncIfConnected(() => backendApi.listTickets()),
    ])
    if (pr.synced && pr.data) {
      Object.assign(profile, {
        displayName: pr.data.displayName || profile.displayName,
        username: pr.data.username || profile.username,
        staffNo: pr.data.staffNo || profile.staffNo,
        title: pr.data.title || profile.title,
        phone: pr.data.phone || profile.phone,
        roleName: pr.data.roleName || profile.roleName,
        departmentName: pr.data.departmentName || profile.departmentName,
        departmentPhone: pr.data.departmentPhone || profile.departmentPhone,
      })
    }
    if (ptRes.synced && Array.isArray(ptRes.data)) {
      patients.value = ptRes.data.map(normalizeBackendPatient)
      stats.patients = patients.value.length
      if (!selectedPatientId.value && patients.value.length) {
        selectedPatientId.value = patients.value.find(p => !p.userId)?.id || patients.value[0].id
      }
    } else {
      patients.value = store.visiblePatients
      stats.patients = patients.value.length
      selectedPatientId.value = patients.value[0]?.id || 1
    }
    if (plRes.synced && Array.isArray(plRes.data)) {
      stats.pendingPlans = plRes.data.filter(p => p.state !== 2 && p.state !== 4).length
    } else {
      stats.pendingPlans = store.plans.filter(p => p.state !== '已访' && p.state !== '暂停').length
    }
    if (tkRes.synced && Array.isArray(tkRes.data)) {
      stats.openTickets = tkRes.data.filter(t => t.state !== 3).length
    } else {
      stats.openTickets = store.tickets.filter(t => t.staffId === store.session.staffId && t.state !== '已结束').length
    }
  } catch {
    patients.value = store.visiblePatients
    stats.patients = patients.value.length
    selectedPatientId.value = patients.value[0]?.id || 1
  }
}

onMounted(loadData)

async function issueCode() {
  if (!selectedPatientId.value) { ElMessage.warning('请先选择患者'); return }
  issuing.value = true
  try {
    const r = await syncIfConnected(() => backendApi.issueBindCode(selectedPatientId.value))
    if (r.synced && r.data) {
      latestBindCode.value = {
        code: r.data.code,
        expiresAt: formatDateTime(r.data.expiresAt),
      }
      ElMessage.success(`已签发 24h 绑定码：${r.data.code}，二维码已刷新`)
      return
    }
    const rec = store.issueBindCode(selectedPatientId.value)
    latestBindCode.value = { code: rec.code, expiresAt: rec.expiresAt }
    ElMessage.success(`已签发 24h 绑定码：${rec.code}`)
  } catch (e) {
    ElMessage.error(e.message || '签发绑定码失败')
  } finally {
    issuing.value = false
  }
}
</script>
