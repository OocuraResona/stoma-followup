<template>
  <div>
    <!-- P-33 知识库审核 -->
    <div v-if="tab === 'kb'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>AI 知识库版本审核 <el-tag size="small">P-33 · IF-63 / IF-64</el-tag></h2>
          <p>科室负责人审核知识库切片、医务科复核应答边界；患者端 AI 仅检索已发布知识版本</p>
        </div>
        <el-button type="primary" size="small" @click="publishNewKb">基于当前已发布宣教生成新知识版（IF-64）</el-button>
      </div>
      <el-table :data="store.knowledge" border stripe>
        <el-table-column prop="version" label="知识版本" width="110" />
        <el-table-column label="纳入宣教数" width="110"><template #default="{ row }">{{ row.articleIds.length }} 篇</template></el-table-column>
        <el-table-column prop="reviewer" label="审核人" width="160" />
        <el-table-column prop="medicalCheck" label="医务科边界复核说明" />
        <el-table-column prop="status" label="状态" width="95"><template #default="{ row }"><el-tag type="success">{{ row.status }}</el-tag></template></el-table-column>
        <el-table-column prop="updatedAt" label="发布时间" width="150" />
      </el-table>
    </div>

    <!-- P-34 提示词管理 -->
    <div v-else-if="tab === 'prompt'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>AI 提示词与安全边界管理 <el-tag size="small">P-34 · IF-65 / IF-66</el-tag></h2>
          <p>维护系统提示词版本，强制声明“仅依已审核资料作答、禁医疗诊断、命中急症词强拦截”</p>
        </div>
      </div>

      <el-form label-width="95px" style="max-width:780px;margin-bottom:16px;">
        <el-form-item label="新版提示词">
          <el-input v-model="newPrompt" type="textarea" rows="3" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="savePrompt">发布并启用新版提示词（IF-66）</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="store.prompts" border size="small">
        <el-table-column prop="version" label="版本号" width="95" />
        <el-table-column prop="content" label="提示词正文" />
        <el-table-column label="启用态" width="95">
          <template #default="{ row }"><el-tag :type="row.active ? 'success' : 'info'">{{ row.active ? '当前启用' : '历史归档' }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="updatedAt" label="更新时间" width="150" />
      </el-table>
    </div>

    <!-- P-35 咨询转派 -->
    <div v-else class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>人工咨询工单监控与转派 <el-tag size="small">P-35 · IF-14 / IF-67</el-tag></h2>
          <p>对超时未受理或需造口治疗师介入的工单执行转派，完整记录历次转派轨迹（transfer_log）</p>
        </div>
      </div>

      <el-table :data="store.tickets" border stripe>
        <el-table-column prop="id" label="工单号" width="75" />
        <el-table-column label="患者" width="95">
          <template #default="{ row }">{{ store.getPatientById(row.patientId)?.name }}</template>
        </el-table-column>
        <el-table-column label="当前承接医护" width="120">
          <template #default="{ row }">{{ store.getStaffName(row.staffId) }}</template>
        </el-table-column>
        <el-table-column prop="content" label="咨询内容" />
        <el-table-column label="状态 / 超时" width="140">
          <template #default="{ row }">
            <el-tag :type="row.state === '待受理' ? 'danger' : 'success'">{{ row.state }}</el-tag>
            <el-tag v-if="row.timeoutAlert && row.state === '待受理'" type="warning" size="small" style="margin-left:4px;">超24h</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="转派轨迹">
          <template #default="{ row }">
            <span v-if="row.transferLog.length">{{ row.transferLog.join('；') }}</span>
            <span v-else style="color:#99aabb;">无转派</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="130">
          <template #default="{ row }">
            <el-button v-if="row.state !== '已结束'" size="small" type="warning" @click="openTransfer(row)">转派医护(IF-67)</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-dialog v-model="showTrans" title="转派人工咨询工单（IF-67）" width="440px">
        <el-form label-width="95px">
          <el-form-item label="接收医护">
            <el-select v-model="transTarget" style="width:100%;">
              <el-option v-for="s in store.staff.filter(x => x.id !== 1)" :key="s.id" :label="`${s.name}（${s.title}）`" :value="s.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="转派原因"><el-input v-model="transReason" placeholder="如：原医护休假 / 需造口治疗师评估" /></el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showTrans = false">取消</el-button>
          <el-button type="primary" @click="doTransfer">确认转派</el-button>
        </template>
      </el-dialog>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useAppStore } from '../../stores/appStore'

defineProps({ tab: { type: String, default: 'kb' } })
const store = useAppStore()
const newPrompt = ref(store.prompts[0]?.content || '')
const showTrans = ref(false)
const transRow = ref(null)
const transTarget = ref(3)
const transReason = ref('原负责医护外出，转派造口治疗师优先处理')

function publishNewKb() {
  const pubIds = store.articles.filter(a => a.status === '已发布').map(a => a.id)
  const ver = `KB-v1.${store.knowledge.length}`
  store.knowledge.unshift({ id: Date.now(), version: ver, articleIds: pubIds, status: '已发布', reviewer: '张敏（科室负责人）', medicalCheck: '医务科已复核应答边界与急症词库', updatedAt: '2026-12-29 11:12' })
  store.logAudit('审核发布知识库版本', `${ver}（纳入 ${pubIds.length} 篇已审宣教）`)
  ElMessage.success(`知识库新版本 ${ver} 已生效`)
}

function savePrompt() {
  if (!newPrompt.value.trim()) return
  store.prompts.forEach(p => { p.active = false })
  const ver = `P-v1.${store.prompts.length}`
  store.prompts.unshift({ id: Date.now(), version: ver, active: true, content: newPrompt.value.trim(), updatedAt: '2026-12-29 11:12' })
  store.logAudit('发布并启用新提示词', ver)
  ElMessage.success(`提示词 ${ver} 已启用`)
}

function openTransfer(row) {
  transRow.value = row
  transTarget.value = row.staffId === 2 ? 3 : 2
  showTrans.value = true
}

function doTransfer() {
  const fromName = store.getStaffName(transRow.value.staffId)
  const toName = store.getStaffName(transTarget.value)
  transRow.value.staffId = transTarget.value
  transRow.value.transferLog.push(`${fromName}→${toName}（${transReason.value}）`)
  store.logAudit('转派人工咨询工单', `工单#${transRow.value.id} ${fromName}->${toName}`)
  ElMessage.success(`工单已转派给 ${toName}`)
  showTrans.value = false
}
</script>
