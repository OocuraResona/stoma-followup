<template>
  <div>
    <div class="page-card" style="padding:12px 18px;">
      <div style="display:flex;align-items:center;justify-content:space-between;flex-wrap:wrap;gap:10px;">
        <div style="display:flex;align-items:center;gap:10px;">
          <b>当前操作患者：</b>
          <el-select v-model="patientId" size="small" style="width:220px;">
            <el-option v-for="p in store.visiblePatients" :key="p.id" :label="`${p.fileNo} · ${p.name}`" :value="p.id" />
          </el-select>
        </div>
        <el-button-group size="small">
          <el-button :type="tab === 'assessment' ? 'primary' : 'default'" @click="router.push({ path: '/nurse/assessment', query: { patientId } })">P-14 访前评估</el-button>
          <el-button :type="tab === 'surgery' ? 'primary' : 'default'" @click="router.push({ path: '/nurse/surgery', query: { patientId } })">P-15 手术登记</el-button>
          <el-button :type="tab === 'teaching' ? 'primary' : 'default'" @click="router.push({ path: '/nurse/teaching', query: { patientId } })">P-16 出院宣教</el-button>
        </el-button-group>
      </div>
    </div>

    <!-- P-14 访前评估 -->
    <div v-if="tab === 'assessment'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>出院前 4 维访前评估 <el-tag size="small">P-14 · IF-26</el-tag></h2>
          <p>按造口局部、排泄物性状、心理状态、自理能力四维记录；修订时自动递增版本号并留存修订原因</p>
        </div>
      </div>

      <el-form :model="assForm" label-width="110px" style="max-width:760px;">
        <el-form-item label="造口局部状况" required><el-input v-model="assForm.localCond" /></el-form-item>
        <el-form-item label="排泄物性状" required><el-input v-model="assForm.stoolCond" /></el-form-item>
        <el-form-item label="心理与支持" required><el-input v-model="assForm.psychState" /></el-form-item>
        <el-form-item label="自理能力" required><el-input v-model="assForm.selfCare" /></el-form-item>
        <el-form-item label="综合评估意见" required><el-input v-model="assForm.opinion" type="textarea" rows="2" /></el-form-item>
        <el-form-item v-if="patientAssessments.length > 0" label="修订原因" required>
          <el-input v-model="assForm.revisionReason" placeholder="已有评估记录，保存新版本须注明修订原因" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="saveAssessment">保存访前评估（v{{ patientAssessments.length + 1 }}）</el-button>
        </el-form-item>
      </el-form>

      <el-divider>历史评估版本（保留全部快照）</el-divider>
      <el-table :data="patientAssessments" border size="small">
        <el-table-column prop="version" label="版本" width="70">
          <template #default="{ row }">v{{ row.version }}</template>
        </el-table-column>
        <el-table-column prop="localCond" label="造口局部" />
        <el-table-column prop="selfCare" label="自理能力" />
        <el-table-column prop="opinion" label="综合意见" />
        <el-table-column prop="revisionReason" label="修订原因" width="140" />
        <el-table-column prop="assessedAt" label="评估时间" width="145" />
      </el-table>
    </div>

    <!-- P-15 手术登记与更正出院日重排 -->
    <div v-else-if="tab === 'surgery'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>手术与出院信息登记 <el-tag size="small">P-15 · IF-27 / IF-77</el-tag></h2>
          <p>拒绝出院日早于手术日；已排期患者更正出院日时，仅重排未完成随访任务并留痕</p>
        </div>
      </div>

      <el-form :model="surgForm" label-width="105px" style="max-width:680px;">
        <el-form-item label="原发病种" required><el-input v-model="surgForm.diagnosis" placeholder="如：直肠癌 / 结肠癌" /></el-form-item>
        <el-form-item label="造口类型" required>
          <el-select v-model="surgForm.stomaType" style="width:100%;">
            <el-option value="结肠造口（永久）" label="结肠造口（永久）" />
            <el-option value="回肠造口（临时）" label="回肠造口（临时）" />
            <el-option value="结肠造口（临时）" label="结肠造口（临时）" />
          </el-select>
        </el-form-item>
        <el-form-item label="手术日期" required><el-input v-model="surgForm.surgeryDate" placeholder="YYYY-MM-DD" /></el-form-item>
        <el-form-item label="出院日期(D0)" required><el-input v-model="surgForm.dischargeDate" placeholder="YYYY-MM-DD" /></el-form-item>
        <el-form-item label="手术备注"><el-input v-model="surgForm.note" /></el-form-item>
        <el-form-item>
          <el-button type="primary" @click="saveSurgery">登记新手术记录（IF-27）</el-button>
        </el-form-item>
      </el-form>

      <el-divider>已登记手术记录（支持更正出院日重排 IF-77）</el-divider>
      <el-table :data="patientSurgeries" border size="small">
        <el-table-column prop="id" label="手术号" width="75" />
        <el-table-column prop="diagnosis" label="病种" width="110" />
        <el-table-column prop="stomaType" label="造口类型" width="140" />
        <el-table-column prop="surgeryDate" label="手术日" width="115" />
        <el-table-column prop="dischargeDate" label="出院日(D0)" width="115" />
        <el-table-column prop="note" label="备注" />
        <el-table-column label="操作" width="230">
          <template #default="{ row }">
            <el-button size="small" type="warning" link @click="openReschedule(row)">更正出院日重排(IF-77)</el-button>
            <el-button size="small" type="success" link @click="router.push({ path: '/nurse/plan-gen', query: { patientId } })">去生成计划</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-dialog v-model="showResched" title="更正出院日并重排未完成计划（IF-77）" width="460px">
        <el-form label-width="105px">
          <el-form-item label="新出院日期"><el-input v-model="resched.date" placeholder="YYYY-MM-DD" /></el-form-item>
          <el-form-item label="调整原因" required><el-input v-model="resched.reason" placeholder="如：伤口延迟愈合顺延出院 3 天" /></el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showResched = false">取消</el-button>
          <el-button type="primary" @click="doReschedule">确认重排</el-button>
        </template>
      </el-dialog>
    </div>

    <!-- P-16 出院宣教与推送资料 -->
    <div v-else class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>出院宣教记录与宣教资料推送 <el-tag size="small">P-16 · IF-28 / IF-29 / IF-30</el-tag></h2>
          <p>登记面对面出院宣教掌握度，并可向患者端 H5 推送已审核发布的宣教图文资料</p>
        </div>
      </div>

      <el-row :gutter="18">
        <el-col :span="12">
          <h4 style="margin:0 0 10px;color:#173a5e;">登记出院宣教记录（IF-29）</h4>
          <el-form :model="teachForm" label-width="85px">
            <el-form-item label="宣教日期"><el-input v-model="teachForm.teachDate" /></el-form-item>
            <el-form-item label="宣教主题" required><el-input v-model="teachForm.topic" /></el-form-item>
            <el-form-item label="掌握情况">
              <el-select v-model="teachForm.mastery" style="width:100%;">
                <el-option value="完全掌握（能独立复述并操作）" label="完全掌握（能独立复述并操作）" />
                <el-option value="基本掌握（需家属协助）" label="基本掌握（需家属协助）" />
                <el-option value="部分掌握（出院后重点随访）" label="部分掌握（出院后重点随访）" />
              </el-select>
            </el-form-item>
            <el-form-item label="补充备注"><el-input v-model="teachForm.note" /></el-form-item>
            <el-form-item><el-button type="primary" @click="saveTeaching">保存宣教记录</el-button></el-form-item>
          </el-form>
        </el-col>
        <el-col :span="12">
          <h4 style="margin:0 0 10px;color:#173a5e;">推送已审核宣教资料至患者 H5（IF-30）</h4>
          <el-table :data="publishedArticles" border size="small">
            <el-table-column prop="title" label="资料标题" />
            <el-table-column prop="topic" label="分类" width="90" />
            <el-table-column label="操作" width="90">
              <template #default="{ row }">
                <el-button size="small" type="success" link @click="pushArticle(row)">推送</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-col>
      </el-row>

      <el-divider>已保存的出院宣教记录</el-divider>
      <el-table :data="patientTeachings" border size="small">
        <el-table-column prop="teachDate" label="宣教日期" width="115" />
        <el-table-column prop="topic" label="宣教主题" />
        <el-table-column prop="mastery" label="患者掌握情况" width="230" />
        <el-table-column prop="note" label="备注" />
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAppStore } from '../../stores/appStore'

defineProps({ tab: { type: String, default: 'assessment' } })
const route = useRoute()
const router = useRouter()
const store = useAppStore()
const patientId = ref(Number(route.query.patientId) || store.visiblePatients[0]?.id || 1)

const patientAssessments = computed(() => store.assessments.filter(a => a.patientId === patientId.value))
const patientSurgeries = computed(() => store.surgeries.filter(s => s.patientId === patientId.value))
const patientTeachings = computed(() => store.teachings.filter(t => t.patientId === patientId.value))
const publishedArticles = computed(() => store.articles.filter(a => a.status === '已发布'))

const assForm = reactive({
  localCond: '造口色泽红润、周围皮肤完整无渗漏',
  stoolCond: '糊状便、排泄通畅',
  psychState: '情绪较稳定，家属照护意愿高',
  selfCare: '已完成 1 次独立更换造口袋考核',
  opinion: '符合出院居家随访标准',
  revisionReason: ''
})
const surgForm = reactive({ diagnosis: '直肠癌', stomaType: '结肠造口（永久）', surgeryDate: '2026-12-22', dischargeDate: '2026-12-29', note: '' })
const teachForm = reactive({ teachDate: '2026-12-29', topic: '居家造口底盘更换与饮食注意事项', mastery: '完全掌握（能独立复述并操作）', note: '' })
const showResched = ref(false)
const resched = reactive({ surgeryId: null, date: '', reason: '' })

function saveAssessment() {
  if (patientAssessments.value.length > 0 && !assForm.revisionReason.trim()) {
    ElMessage.warning('修订已有评估时必须填写修订原因')
    return
  }
  const ver = patientAssessments.value.length + 1
  store.assessments.unshift({
    id: Date.now(), patientId: patientId.value, staffId: store.session.staffId || 2, version: ver,
    ...assForm, assessedAt: '2026-12-29 10:55'
  })
  store.logAudit('保存访前评估', `患者#${patientId.value} v${ver}`)
  ElMessage.success(`访前评估 v${ver} 已保存`)
  assForm.revisionReason = ''
}

function saveSurgery() {
  if (surgForm.dischargeDate < surgForm.surgeryDate) {
    ElMessage.error('出院日期不可早于手术日期！')
    return
  }
  const id = Math.max(0, ...store.surgeries.map(x => x.id)) + 1
  store.surgeries.unshift({ id, patientId: patientId.value, staffId: store.session.staffId || 2, ...surgForm })
  store.logAudit('登记手术与出院信息', `患者#${patientId.value} 手术#${id}`)
  ElMessage.success('手术记录已保存，可前往 P-17 生成五次随访计划')
}

function openReschedule(row) {
  resched.surgeryId = row.id
  resched.date = row.dischargeDate
  resched.reason = ''
  showResched.value = true
}

function doReschedule() {
  if (!resched.reason.trim()) { ElMessage.warning('请填写调整原因'); return }
  const r = store.rescheduleDischarge(resched.surgeryId, resched.date, resched.reason.trim())
  if (!r.ok) { ElMessage.error(r.msg); return }
  ElMessage.success(`已更正出院日并重排 ${r.count} 条未完成随访任务`)
  showResched.value = false
}

function saveTeaching() {
  if (!teachForm.topic.trim()) { ElMessage.warning('请填写宣教主题'); return }
  store.teachings.unshift({ id: Date.now(), patientId: patientId.value, staffId: store.session.staffId || 2, ...teachForm })
  store.logAudit('登记出院宣教', `患者#${patientId.value} ${teachForm.topic}`)
  ElMessage.success('出院宣教记录已保存')
}

function pushArticle(art) {
  store.pushes.unshift({ id: Date.now(), articleId: art.id, patientId: patientId.value, staffId: store.session.staffId || 2, pushedAt: '2026-12-29 10:58', readAt: '' })
  store.logAudit('推送宣教资料', `患者#${patientId.value} <- ${art.title}`)
  ElMessage.success(`已推送《${art.title}》至患者端 H5（P-05）`)
}
</script>
