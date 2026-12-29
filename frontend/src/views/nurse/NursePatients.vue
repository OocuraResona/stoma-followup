<template>
  <div>
    <!-- P-12 患者列表 -->
    <div v-if="mode === 'list'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>患者列表 <el-tag size="small">P-12 · IF-22 / IF-23</el-tag></h2>
          <p>仅展示本人主管、本人建档（发码阶段）及科室负责人签发限时专项授权的患者档案</p>
        </div>
        <div style="display:flex;gap:8px;">
          <el-input v-model="kw" placeholder="按姓名或档案号搜索" size="small" style="width:200px;" clearable />
          <el-button type="primary" size="small" @click="showCreate = true">新建患者档案（IF-23）</el-button>
        </div>
      </div>

      <el-table :data="filtered" border stripe>
        <el-table-column prop="fileNo" label="档案号" width="120" />
        <el-table-column prop="name" label="姓名" width="90" />
        <el-table-column prop="gender" label="性别" width="65" />
        <el-table-column prop="hospitalNo" label="住院号" width="120" />
        <el-table-column label="手机号（脱敏）" width="130">
          <template #default="{ row }">{{ maskPhone(row.phone) }}</template>
        </el-table-column>
        <el-table-column label="绑定与权限来源" width="160">
          <template #default="{ row }">
            <el-tag size="small" :type="store.getAccessTag(row.id) === '限时专项授权' ? 'warning' : 'success'">
              {{ store.getAccessTag(row.id) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" min-width="260">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="openDetail(row.id)">查看档案(P-13)</el-button>
            <el-button size="small" type="success" link @click="router.push({ path: '/nurse/plan-gen', query: { patientId: row.id } })">发码/排期(P-17)</el-button>
            <el-button size="small" type="warning" link @click="router.push({ path: '/nurse/assessment', query: { patientId: row.id } })">评估(P-14)</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- P-13 患者档案详情与改绑发起 -->
    <div v-else class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>患者档案详情 <el-tag size="small">P-13 · IF-24 / IF-25</el-tag></h2>
          <p>查看完整建档、绑定关系、手术摘要，并可发起主管医护改绑/解绑审批申请</p>
        </div>
        <div style="display:flex;gap:8px;align-items:center;">
          <el-select v-model="selectedId" size="small" style="width:200px;" placeholder="选择患者">
            <el-option v-for="p in store.visiblePatients" :key="p.id" :label="`${p.fileNo} - ${p.name}`" :value="p.id" />
          </el-select>
          <el-button size="small" type="warning" @click="showChange = true">发起改绑/解绑申请（IF-25）</el-button>
        </div>
      </div>

      <el-descriptions v-if="curPatient" :column="3" border>
        <el-descriptions-item label="档案号">{{ curPatient.fileNo }}</el-descriptions-item>
        <el-descriptions-item label="姓名">{{ curPatient.name }}</el-descriptions-item>
        <el-descriptions-item label="性别 / 出生日期">{{ curPatient.gender }} / {{ curPatient.birth }}</el-descriptions-item>
        <el-descriptions-item label="住院号">{{ curPatient.hospitalNo }}</el-descriptions-item>
        <el-descriptions-item label="脱敏手机号">{{ maskPhone(curPatient.phone) }}</el-descriptions-item>
        <el-descriptions-item label="账号状态">
          <el-tag size="small" :type="curPatient.userId ? 'success' : 'info'">{{ curPatient.userId ? '已扫码激活' : '未激活（待扫码）' }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="当前主管医护">
          {{ activeBind ? store.getStaffName(activeBind.staffId) : '未绑定（请去 P-17 发码）' }}
        </el-descriptions-item>
        <el-descriptions-item label="访问权限来源">{{ store.getAccessTag(curPatient.id) }}</el-descriptions-item>
        <el-descriptions-item label="快捷操作">
          <el-button size="small" type="primary" link @click="router.push({ path: '/nurse/assessment', query: { patientId: curPatient.id } })">P-14 访前评估</el-button>
          <el-button size="small" type="primary" link @click="router.push({ path: '/nurse/surgery', query: { patientId: curPatient.id } })">P-15 手术登记</el-button>
          <el-button size="small" type="primary" link @click="router.push({ path: '/nurse/teaching', query: { patientId: curPatient.id } })">P-16 出院宣教</el-button>
          <el-button size="small" type="success" link @click="router.push({ path: '/nurse/plan-gen', query: { patientId: curPatient.id } })">P-17 发码/计划</el-button>
        </el-descriptions-item>
      </el-descriptions>
    </div>

    <!-- 新建患者弹窗 -->
    <el-dialog v-model="showCreate" title="新建患者档案（IF-23）" width="480px">
      <el-form :model="newForm" label-width="95px">
        <el-form-item label="姓名" required><el-input v-model="newForm.name" /></el-form-item>
        <el-form-item label="性别" required>
          <el-radio-group v-model="newForm.gender"><el-radio value="男">男</el-radio><el-radio value="女">女</el-radio></el-radio-group>
        </el-form-item>
        <el-form-item label="出生日期"><el-input v-model="newForm.birth" placeholder="YYYY-MM-DD" /></el-form-item>
        <el-form-item label="手机号" required><el-input v-model="newForm.phone" placeholder="11位手机号（库内密文存储）" /></el-form-item>
        <el-form-item label="住院号" required><el-input v-model="newForm.hospitalNo" placeholder="如 ZY20261229" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreate = false">取消</el-button>
        <el-button type="primary" @click="doCreate">保存档案</el-button>
      </template>
    </el-dialog>

    <!-- 改绑申请弹窗 -->
    <el-dialog v-model="showChange" title="发起主管医护改绑/解绑申请（IF-25）" width="480px">
      <el-form :model="changeForm" label-width="100px">
        <el-form-item label="变更类型">
          <el-radio-group v-model="changeForm.kind">
            <el-radio value="改绑主管医护">改绑主管医护</el-radio>
            <el-radio value="解除绑定">解除绑定</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="changeForm.kind === '改绑主管医护'" label="目标接手医护">
          <el-select v-model="changeForm.targetStaffId" style="width:100%;">
            <el-option v-for="s in store.staff.filter(x => x.id !== 1)" :key="s.id" :label="`${s.name}（${s.title}）`" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="变更理由" required>
          <el-input v-model="changeForm.reason" type="textarea" rows="3" placeholder="填写交接原因，提交后由科室负责人 P-29 审批" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showChange = false">取消</el-button>
        <el-button type="primary" @click="doSubmitChange">提交审批</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAppStore, maskPhone } from '../../stores/appStore'

defineProps({ mode: { type: String, default: 'list' } })
const route = useRoute()
const router = useRouter()
const store = useAppStore()

const kw = ref('')
const showCreate = ref(false)
const showChange = ref(false)
const selectedId = ref(Number(route.query.patientId) || store.visiblePatients[0]?.id || 1)

const filtered = computed(() =>
  store.visiblePatients.filter(p => !kw.value || p.name.includes(kw.value) || p.fileNo.includes(kw.value))
)
const curPatient = computed(() => store.patients.find(p => p.id === selectedId.value))
const activeBind = computed(() => curPatient.value ? store.getActiveBinding(curPatient.value.id) : null)

const newForm = reactive({ name: '', gender: '男', birth: '1968-06-01', phone: '', hospitalNo: 'ZY20261229' })
const changeForm = reactive({ kind: '改绑主管医护', targetStaffId: 3, reason: '' })

function openDetail(pid) {
  selectedId.value = pid
  router.push({ path: '/nurse/patient-detail', query: { patientId: pid } })
}

function doCreate() {
  if (!newForm.name || !newForm.phone || !newForm.hospitalNo) {
    ElMessage.warning('请填写必填字段')
    return
  }
  const p = store.createPatient({ ...newForm })
  ElMessage.success(`建档成功！档案号 ${p.fileNo}，请前往 P-17 签发绑定码`)
  showCreate.value = false
  Object.assign(newForm, { name: '', gender: '男', birth: '1968-06-01', phone: '', hospitalNo: '' })
}

function doSubmitChange() {
  if (!changeForm.reason.trim()) { ElMessage.warning('请填写变更理由'); return }
  const b = activeBind.value
  if (!b) { ElMessage.warning('该患者当前无有效绑定关系'); return }
  store.changes.unshift({
    id: Date.now(), bindingId: b.id, patientId: curPatient.value.id, fromStaffId: b.staffId,
    targetStaffId: changeForm.kind === '改绑主管医护' ? changeForm.targetStaffId : null,
    kind: changeForm.kind, reason: changeForm.reason.trim(), state: '待审批', opinion: '', reviewerId: null, createdAt: '2026-12-29 10:55'
  })
  store.logAudit('发起绑定变更申请', `患者 ${curPatient.value.fileNo} (${changeForm.kind})`)
  ElMessage.success('已提交至科室负责人（P-29 绑定审批）')
  showChange.value = false
  changeForm.reason = ''
}
</script>
