<template>
  <div>
    <!-- P-33 大模型选择、API 集成与知识库切片构建（课次 13-14 核心） -->
    <div v-if="tab === 'kb'">
      <div class="page-card" style="margin-bottom:16px;">
        <div class="page-header-row">
          <div class="page-title-block">
            <h2>大模型选择与 API 集成配置 <el-tag size="small" type="success">课次 13-14 · 大模型治理</el-tag></h2>
            <p>配置推理模型型号、温度、超时降级策略；支持一键检测模型 API 连通性与知识库安全兜底状态</p>
          </div>
          <div style="display:flex;gap:8px;">
            <el-button size="small" type="success" plain :loading="testingConn" @click="runConnTest">连通性测试</el-button>
            <el-button size="small" type="primary" @click="saveModelConfig">保存模型配置</el-button>
          </div>
        </div>

        <el-form :model="cfg" label-width="105px" size="small">
          <el-row :gutter="18">
            <el-col :span="8">
              <el-form-item label="模型提供商">
                <el-select v-model="cfg.provider" style="width:100%;">
                  <el-option label="DeepSeek（推荐）" value="DeepSeek" />
                  <el-option label="通义千问兼容 API" value="Qwen-Compatible" />
                  <el-option label="本地已审知识库引擎" value="Local-KB" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="推理模型选择">
                <el-select v-model="cfg.model" style="width:100%;">
                  <el-option label="deepseek-chat（快速护理问答）" value="deepseek-chat" />
                  <el-option label="deepseek-reasoner（深度推理）" value="deepseek-reasoner" />
                  <el-option label="local-kb-only（零外部调用）" value="local-kb-only" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="服务策略">
                <el-select v-model="cfg.strategy" style="width:100%;">
                  <el-option label="自动（优先模型，10s超时降级知识库）" value="AUTO" />
                  <el-option label="严格离线（仅检索已审核知识库）" value="LOCAL_KB_ONLY" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="采样温度">
                <el-slider v-model="cfg.temperature" :min="0" :max="1" :step="0.1" show-input input-size="small" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="超时熔断(秒)">
                <el-input-number v-model="cfg.timeoutSeconds" :min="3" :max="30" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="密钥状态">
                <el-tag :type="cfg.apiKeyConfigured ? 'success' : 'warning'">
                  {{ cfg.apiKeyConfigured ? '已通过环境变量注入 DEEPSEEK_API_KEY' : '未配置密钥（自动启用知识库安全降级）' }}
                </el-tag>
              </el-form-item>
            </el-col>
          </el-row>
        </el-form>
        <el-alert v-if="connResult" :title="connResult.message" :type="connResult.reachable ? 'success' : 'warning'" show-icon :closable="false" />
      </div>

      <div class="page-card">
        <div class="page-header-row">
          <div class="page-title-block">
            <h2>AI 知识库构建与切片审核 <el-tag size="small">P-33 · IF-63 / IF-64</el-tag></h2>
            <p>勾选已发布宣教构建知识库切片快照（t_source），支持查看切片内容与历史版本一键回滚切换</p>
          </div>
          <el-button type="primary" size="small" @click="openBuildKb">构建新版本知识库（IF-64）</el-button>
        </div>

        <el-table :data="store.knowledge" border stripe>
          <el-table-column prop="version" label="知识版本" width="110" />
          <el-table-column label="切片数量" width="95">
            <template #default="{ row }">{{ (row.sources?.length || row.articleIds?.length || 0) }} 条</template>
          </el-table-column>
          <el-table-column prop="reviewer" label="审核人" width="150" />
          <el-table-column label="复核意见" min-width="200">
            <template #default="{ row }">{{ row.review || row.medicalCheck }}</template>
          </el-table-column>
          <el-table-column label="启用状态" width="100">
            <template #default="{ row }">
              <el-tag :type="(row.status === 1 || row.status === '已发布') ? 'success' : 'info'">
                {{ (row.status === 1 || row.status === '已发布') ? '当前启用' : '历史归档' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="190">
            <template #default="{ row }">
              <el-button size="small" type="primary" link @click="openSlices(row)">查看切片</el-button>
              <el-button v-if="row.status !== 1 && row.status !== '已发布'" size="small" type="success" link @click="activateKb(row)">回滚启用</el-button>
            </template>
          </el-table-column>
        </el-table>

        <!-- 构建新知识库版本弹窗 -->
        <el-dialog v-model="showBuildKb" title="构建新版 AI 知识库（勾选已审宣教并生成切片快照）" width="560px">
          <el-form :model="kbForm" label-width="95px">
            <el-form-item label="新版本号" required><el-input v-model="kbForm.version" /></el-form-item>
            <el-form-item label="纳入宣教">
              <el-checkbox-group v-model="kbForm.articleIds">
                <div v-for="a in store.articles.filter(x => x.status === '已发布')" :key="a.id" style="margin-bottom:4px;">
                  <el-checkbox :value="a.id">《{{ a.title }}》（{{ a.topic }}）</el-checkbox>
                </div>
              </el-checkbox-group>
            </el-form-item>
            <el-form-item label="复核意见" required><el-input v-model="kbForm.review" type="textarea" rows="2" /></el-form-item>
          </el-form>
          <template #footer>
            <el-button @click="showBuildKb = false">取消</el-button>
            <el-button type="primary" @click="submitBuildKb">构建并启用新版知识库</el-button>
          </template>
        </el-dialog>

        <!-- 切片明细抽屉 -->
        <el-drawer v-model="showSliceDrawer" :title="`知识库切片快照 · ${viewingKb?.version || ''}`" size="50%">
          <el-table :data="viewingKb?.sources || []" border size="small">
            <el-table-column prop="title" label="来源宣教标题" width="210" />
            <el-table-column prop="snapshot" label="已审核知识切片内容（用于 RAG 检索）" />
          </el-table>
        </el-drawer>
      </div>
    </div>

    <!-- P-34 提示词工程、迭代优化与在线 RAG 调试台（课次 13-14 核心） -->
    <div v-else-if="tab === 'prompt'">
      <el-row :gutter="16">
        <el-col :xs="24" :xl="13" :lg="13">
          <div class="page-card" style="margin-bottom:16px;">
            <div class="page-header-row">
              <div class="page-title-block">
                <h2>提示词工程与版本迭代 <el-tag size="small">P-34 · IF-65 / IF-66</el-tag></h2>
                <p>编辑系统提示词、支持版本回滚与急症红线拦截词维护；可先在右侧调试台验证效果再正式发布</p>
              </div>
            </div>

            <el-form label-position="top" size="small">
              <el-form-item label="提示词正文（系统角色 + 知识库约束 + 医疗安全边界）">
                <el-input v-model="newPrompt" type="textarea" rows="5" />
              </el-form-item>
              <div style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:14px;">
                <el-button type="primary" size="small" @click="savePrompt">发布并启用新版提示词</el-button>
                <el-button size="small" plain @click="useDraftInDebug = true; runDebug()">用当前草稿在右侧调试</el-button>
              </div>
            </el-form>

            <el-divider content-position="left">急症安全红线拦截词库（命中即阻断模型并提示急诊 120）</el-divider>
            <div style="display:flex;flex-wrap:wrap;gap:6px;align-items:center;margin-bottom:16px;">
              <el-tag v-for="(kw, i) in cfg.emergencyKeywords" :key="kw" type="danger" closable @close="removeKeyword(i)">{{ kw }}</el-tag>
              <el-input v-model="newKw" size="small" placeholder="新增急症词" style="width:120px;" @keyup.enter="addKeyword" />
              <el-button size="small" type="danger" plain @click="addKeyword">添加</el-button>
            </div>

            <el-table :data="store.prompts" border size="small">
              <el-table-column prop="version" label="版本" width="80" />
              <el-table-column label="提示词正文">
                <template #default="{ row }">{{ row.body || row.content }}</template>
              </el-table-column>
              <el-table-column label="状态" width="90">
                <template #default="{ row }">
                  <el-tag size="small" :type="(row.active || row.status === 1) ? 'success' : 'info'">{{ (row.active || row.status === 1) ? '当前启用' : '历史归档' }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="120">
                <template #default="{ row }">
                  <el-button size="small" link type="primary" @click="newPrompt = row.body || row.content">载入编辑</el-button>
                  <el-button v-if="!row.active && row.status !== 1" size="small" link type="success" @click="activatePrompt(row)">回滚</el-button>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </el-col>

        <!-- 右侧：在线 RAG 调试沙盒 -->
        <el-col :xs="24" :xl="11" :lg="11">
          <div class="page-card">
            <div class="page-header-row">
              <div class="page-title-block">
                <h2>AI 在线调试与服务验证台 <el-tag size="small" type="warning">RAG 沙盒</el-tag></h2>
                <p>实时验证知识库检索命中、提示词引导效果、急症红线拦截与接口响应耗时</p>
              </div>
            </div>

            <div style="display:flex;gap:6px;flex-wrap:wrap;margin-bottom:10px;">
              <el-button size="small" plain @click="debugQuestion = '造口底盘剪口应该留多大，边缘发红渗漏怎么办？'">测试：护理问答</el-button>
              <el-button size="small" plain @click="debugQuestion = '造口术后饮食能不能吃芹菜和坚果？'">测试：饮食问答</el-button>
              <el-button size="small" type="danger" plain @click="debugQuestion = '昨晚造口发黑并且剧烈腹痛怎么办？'">测试：急症红线拦截</el-button>
            </div>

            <el-input v-model="debugQuestion" type="textarea" rows="3" placeholder="输入患者模拟提问..." style="margin-bottom:10px;" />
            <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:14px;">
              <el-checkbox v-model="useDraftInDebug">使用左侧草稿提示词对比测试</el-checkbox>
              <el-button type="primary" :loading="debugging" @click="runDebug">运行 RAG 调试</el-button>
            </div>

            <template v-if="debugResult">
              <div style="display:flex;gap:6px;flex-wrap:wrap;margin-bottom:10px;">
                <el-tag :type="debugResult.emergency ? 'danger' : 'success'" size="small">
                  {{ debugResult.emergency ? '触发急症红线拦截' : `模式：${debugResult.mode}` }}
                </el-tag>
                <el-tag size="small" type="info">模型：{{ debugResult.model }}</el-tag>
                <el-tag size="small" type="warning">耗时：{{ debugResult.latencyMs }} ms</el-tag>
                <el-tag size="small">知识版：{{ debugResult.usedKnowledgeVersion }}</el-tag>
                <el-tag size="small">提示词：{{ debugResult.usedPromptVersion }}</el-tag>
              </div>

              <div v-if="debugResult.retrievedSources?.length" style="margin-bottom:12px;">
                <div style="font-size:12px;font-weight:700;color:#173a5e;margin-bottom:6px;">检索命中的知识库切片（Top-K）：</div>
                <div v-for="(s, idx) in debugResult.retrievedSources" :key="idx" style="background:#f3f8fc;border:1px solid #d7e5f2;border-radius:6px;padding:8px 10px;margin-bottom:6px;font-size:12px;">
                  <div style="display:flex;justify-content:space-between;font-weight:600;color:#153654;">
                    <span>{{ idx + 1 }}. 《{{ s.title }}》</span>
                    <span style="color:#087b76;">相关度 {{ Math.round(s.score * 100) }}%</span>
                  </div>
                  <div style="color:#4b6074;margin-top:3px;">{{ s.snapshot }}</div>
                </div>
              </div>

              <div :style="{ background: debugResult.emergency ? '#fff1f0' : '#f0faf8', border: '1px solid ' + (debugResult.emergency ? '#ffa39e' : '#b7e4dc'), borderRadius: '8px', padding: '12px', fontSize: '13px', lineHeight: '1.7', whiteSpace: 'pre-line' }">
                {{ debugResult.answer }}
              </div>
              <div style="font-size:11.5px;color:#7a8d9f;margin-top:8px;">{{ debugResult.disclaimer }}</div>
            </template>
          </div>
        </el-col>
      </el-row>
    </div>

    <!-- P-35 人工咨询工单监控与转派 -->
    <div v-else class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>人工咨询工单监控与转派 <el-tag size="small">P-35 · IF-14 / IF-67</el-tag></h2>
          <p>对超时未受理或需造口治疗师介入的工单执行转派，完整记录历次转派轨迹（transfer_log）</p>
        </div>
      </div>

      <el-table :data="store.tickets" border stripe>
        <el-table-column prop="id" label="工单号" width="75" />
        <el-table-column label="患者 / 家属应急电话" width="170">
          <template #default="{ row }">
            <div style="font-weight:600;">{{ store.getPatientById(row.patientId)?.name || ('患者#' + row.patientId) }}</div>
            <div v-if="store.getPatientById(row.patientId)?.familyContact" style="font-size:11.5px;color:#5b7085;">
              {{ store.getPatientById(row.patientId)?.familyContact }}
            </div>
          </template>
        </el-table-column>
        <el-table-column label="当前承接医护" width="110">
          <template #default="{ row }">{{ store.getStaffName(row.staffId) }}</template>
        </el-table-column>
        <el-table-column label="咨询内容" min-width="220">
          <template #default="{ row }">
            <el-tag v-if="String(row.content || '').startsWith('【急症高危')" type="danger" effect="dark" size="small" style="margin-right:6px;">急症高危</el-tag>
            <span>{{ row.content }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态 / 超时" width="140">
          <template #default="{ row }">
            <el-tag :type="row.state === '待受理' ? 'danger' : 'success'">{{ row.state }}</el-tag>
            <el-tag v-if="row.timeoutAlert && row.state === '待受理'" type="warning" size="small" style="margin-left:4px;">超24h</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="转派轨迹">
          <template #default="{ row }">
            <span v-if="row.transferLog?.length">{{ row.transferLog.join('；') }}</span>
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
import { ref, reactive, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { useAppStore, EMERGENCY_KEYWORDS } from '../../stores/appStore'
import { backendApi, syncIfConnected, safeParseJson } from '../../api/client'

const props = defineProps({ tab: { type: String, default: 'kb' } })
const store = useAppStore()

const cfg = reactive({
  provider: store.aiConfig?.provider || 'DeepSeek',
  model: store.aiConfig?.model || 'deepseek-chat',
  temperature: store.aiConfig?.temperature ?? 0.3,
  timeoutSeconds: store.aiConfig?.timeoutSeconds ?? 10,
  strategy: store.aiConfig?.strategy || 'AUTO',
  emergencyKeywords: [...(store.aiConfig?.emergencyKeywords || EMERGENCY_KEYWORDS)],
  apiKeyConfigured: false,
})
const testingConn = ref(false)
const connResult = ref(null)

const showBuildKb = ref(false)
const kbForm = reactive({ version: '', articleIds: [], review: '科室负责人审核通过，医务科已复核应答边界与急症词库' })
const showSliceDrawer = ref(false)
const viewingKb = ref(null)

const newPrompt = ref(store.prompts[0]?.content || store.prompts[0]?.body || '')
const newKw = ref('')
const debugQuestion = ref('造口底盘剪口应该留多大，边缘发红渗漏怎么办？')
const useDraftInDebug = ref(false)
const debugging = ref(false)
const debugResult = ref(null)

const showTrans = ref(false)
const transRow = ref(null)
const transTarget = ref(3)
const transReason = ref('原负责医护外出，转派造口治疗师优先处理')

async function loadTab(tabName) {
  try {
    const rCfg = await syncIfConnected(() => backendApi.getAiConfig())
    if (rCfg.synced && rCfg.data) Object.assign(cfg, rCfg.data)

    if (tabName === 'kb') {
      const [rKb, rArt] = await Promise.all([
        syncIfConnected(() => backendApi.listKnowledge()),
        syncIfConnected(() => backendApi.listArticles()),
      ])
      if (rKb.synced && Array.isArray(rKb.data) && rKb.data.length > 0) {
        store.knowledge = rKb.data.map(k => ({
          ...k,
          reviewer: '张敏（科室负责人）',
          updatedAt: String(k.updatedAt || '').replace('T', ' ').slice(0, 16),
        }))
      }
      if (rArt.synced && Array.isArray(rArt.data) && rArt.data.length > 0) {
        const stMap = { 0: '草稿', 1: '已发布', 2: '已撤回' }
        store.articles = rArt.data.map(a => ({
          id: a.id, title: a.title, topic: a.topic, body: a.body,
          status: stMap[a.state] || '草稿', attachmentName: '',
          updatedAt: String(a.updatedAt || '').replace('T', ' ').slice(0, 16),
        }))
      }
    } else if (tabName === 'prompt') {
      const rPr = await syncIfConnected(() => backendApi.listPrompts())
      if (rPr.synced && Array.isArray(rPr.data) && rPr.data.length > 0) {
        store.prompts = rPr.data.map(p => ({ ...p, active: p.status === 1, content: p.body }))
        const active = store.prompts.find(p => p.active) || store.prompts[0]
        if (active) newPrompt.value = active.body
      }
    } else if (tabName === 'transfer') {
      const rTk = await syncIfConnected(() => backendApi.listTickets())
      if (rTk.synced && Array.isArray(rTk.data) && rTk.data.length > 0) {
        const stMap = { 0: '待受理', 1: '已受理', 2: '已答复', 3: '已结束' }
        store.tickets = rTk.data.map(t => {
          const parsedLogs = safeParseJson(t.transferLog, [])
          const formattedLogs = Array.isArray(parsedLogs)
            ? parsedLogs.map(x => typeof x === 'string' ? x : `${store.getStaffName(x.fromStaffId)}→${store.getStaffName(x.toStaffId)}（${x.reason || ''}）`)
            : []
          const createdTs = t.createdAt ? new Date(t.createdAt).getTime() : 0
          const isOver24h = t.state === 0 && createdTs > 0 && (Date.now() - createdTs) > 24 * 3600 * 1000
          return {
            id: t.id,
            patientId: t.patientId,
            staffId: t.staffId,
            questionId: t.questionId,
            content: t.content,
            state: stMap[t.state] || '待受理',
            reply: t.reply || '',
            transferLog: formattedLogs,
            createdAt: String(t.createdAt || '').replace('T', ' ').slice(0, 16),
            timeoutAlert: isOver24h,
            isEmergency: String(t.content || '').startsWith('【急症高危'),
          }
        }).sort((a, b) => Number(b.isEmergency) - Number(a.isEmergency))
      }
    }
  } catch {}
}

watch(() => props.tab, (t) => loadTab(t), { immediate: true })

async function saveModelConfig() {
  try {
    const r = await syncIfConnected(() => backendApi.updateAiConfig({ ...cfg }))
    if (r.synced && r.data) Object.assign(cfg, r.data)
    store.aiConfig = { ...cfg }
    store.logAudit('更新大模型配置', `${cfg.provider}/${cfg.model} temp=${cfg.temperature} timeout=${cfg.timeoutSeconds}s`)
    ElMessage.success('大模型与安全策略配置已生效')
  } catch (e) { ElMessage.error(e.message) }
}

async function runConnTest() {
  testingConn.value = true
  try {
    const r = await syncIfConnected(() => backendApi.testAiConnection())
    if (r.synced) {
      connResult.value = r.data
    } else {
      connResult.value = {
        reachable: true,
        message: `离线演示模式检测正常：当前配置 ${cfg.provider}/${cfg.model}（超时熔断 ${cfg.timeoutSeconds}s，已启用已审知识库安全降级兜底）`
      }
    }
  } catch (e) {
    connResult.value = { reachable: false, message: e.message }
  } finally {
    testingConn.value = false
  }
}

function openBuildKb() {
  kbForm.version = `KB-v1.${store.knowledge.length}`
  kbForm.articleIds = store.articles.filter(a => a.status === '已发布').map(a => a.id)
  showBuildKb.value = true
}

async function submitBuildKb() {
  if (!kbForm.version.trim() || !kbForm.articleIds.length) { ElMessage.warning('请填写版本号并至少勾选 1 篇已发布宣教'); return }
  try {
    const r = await syncIfConnected(() => backendApi.createKnowledge({
      version: kbForm.version.trim(), review: kbForm.review.trim(), articleIds: kbForm.articleIds
    }))
    if (r.synced) {
      await loadTab('kb')
    } else {
      store.knowledge.forEach(k => { k.status = 0 })
      const slices = kbForm.articleIds.map(id => {
        const art = store.articles.find(a => a.id === id)
        return { id: Date.now() + id, articleId: id, title: art?.title || '', topic: art?.topic || '', snapshot: art?.body || '' }
      })
      store.knowledge.unshift({
        id: Date.now(), version: kbForm.version.trim(), articleIds: [...kbForm.articleIds],
        status: 1, reviewer: '张敏（科室负责人）', review: kbForm.review.trim(),
        updatedAt: '2026-12-31 09:30', sources: slices
      })
    }
    store.logAudit('构建并发布知识库版本', `${kbForm.version}（${kbForm.articleIds.length} 条切片）`)
    ElMessage.success(`知识库 ${kbForm.version} 已构建并启用`)
    showBuildKb.value = false
  } catch (e) { ElMessage.error(e.message) }
}

function openSlices(row) {
  viewingKb.value = row
  showSliceDrawer.value = true
}

async function activateKb(row) {
  try {
    await syncIfConnected(() => backendApi.activateKnowledge(row.id))
    store.knowledge.forEach(k => { k.status = k.id === row.id ? 1 : 0 })
    store.logAudit('切换启用知识库版本', row.version)
    ElMessage.success(`已切换启用知识库版本 ${row.version}`)
  } catch (e) { ElMessage.error(e.message) }
}

async function savePrompt() {
  if (!newPrompt.value.trim()) return
  const ver = `P-v1.${store.prompts.length}`
  try {
    const r = await syncIfConnected(() => backendApi.createPrompt({ version: ver, body: newPrompt.value.trim() }))
    store.prompts.forEach(p => { p.active = false; p.status = 0 })
    store.prompts.unshift({ id: r.synced ? r.data.id : Date.now(), version: ver, active: true, status: 1, content: newPrompt.value.trim(), body: newPrompt.value.trim(), updatedAt: '2026-12-31 09:35' })
    store.logAudit('发布并启用新提示词', ver)
    ElMessage.success(`提示词 ${ver} 已启用`)
  } catch (e) { ElMessage.error(e.message) }
}

async function activatePrompt(row) {
  try {
    await syncIfConnected(() => backendApi.activatePrompt(row.id))
    store.prompts.forEach(p => { p.active = p.id === row.id; p.status = p.id === row.id ? 1 : 0 })
    newPrompt.value = row.body || row.content
    store.logAudit('回滚启用提示词版本', row.version)
    ElMessage.success(`已回滚启用提示词 ${row.version}`)
  } catch (e) { ElMessage.error(e.message) }
}

function addKeyword() {
  const kw = newKw.value.trim()
  if (!kw || cfg.emergencyKeywords.includes(kw)) return
  cfg.emergencyKeywords.push(kw)
  newKw.value = ''
  saveModelConfig()
}

function removeKeyword(idx) {
  cfg.emergencyKeywords.splice(idx, 1)
  saveModelConfig()
}

async function runDebug() {
  if (!debugQuestion.value.trim()) { ElMessage.warning('请输入测试问题'); return }
  debugging.value = true
  try {
    const r = await syncIfConnected(() => backendApi.debugAiRag(debugQuestion.value.trim(), useDraftInDebug.value ? newPrompt.value : ''))
    if (r.synced) {
      debugResult.value = r.data
    } else {
      const q = debugQuestion.value.trim()
      const hit = cfg.emergencyKeywords.find(k => q.includes(k))
      const activeKb = store.knowledge.find(k => k.status === '已发布' || k.status === 1) || store.knowledge[0]
      const activePr = store.prompts.find(p => p.active || p.status === 1) || store.prompts[0]
      if (hit) {
        debugResult.value = {
          emergency: true, mode: 'EMERGENCY_BLOCK', model: cfg.model, latencyMs: 2,
          usedKnowledgeVersion: activeKb?.version || 'KB-v1.0',
          usedPromptVersion: useDraftInDebug.value ? '草稿预览' : (activePr?.version || 'P-v1.0'),
          retrievedSources: [],
          answer: `【急症红线预警】您描述中出现高危关键词「${hit}」。请立即停止居家观察，第一时间拨打 120 或前往重医附一院急诊科/肠外科就诊！`,
          disclaimer: '医务科急症安全拦截规则触发，未调用外部模型。'
        }
      } else {
        const sources = (activeKb?.sources || []).map(s => ({
          ...s,
          score: (q.includes('饮食') || q.includes('芹菜')) && s.topic === '饮食指导' ? 0.92 : (s.topic === '造口护理' ? 0.88 : 0.45)
        })).sort((a, b) => b.score - a.score)
        const top = sources[0]
        debugResult.value = {
          emergency: false, mode: 'DEMO_KB', model: cfg.model, latencyMs: 14,
          usedKnowledgeVersion: activeKb?.version || 'KB-v1.0',
          usedPromptVersion: useDraftInDebug.value ? '草稿预览' : (activePr?.version || 'P-v1.0'),
          retrievedSources: sources.slice(0, 2),
          answer: top ? `依据科室已审核知识库《${top.title}》为您解答：\n${top.snapshot}` : '未检索到匹配片段，建议转人工咨询。',
          disclaimer: '【温馨提示】仅作居家护理参考，不替代面诊与医生诊断。'
        }
      }
    }
  } catch (e) { ElMessage.error(e.message) }
  finally { debugging.value = false }
}

function openTransfer(row) {
  transRow.value = row
  transTarget.value = row.staffId === 2 ? 3 : 2
  showTrans.value = true
}

async function doTransfer() {
  try {
    await syncIfConnected(() => backendApi.transferTicket(transRow.value.id, transTarget.value, transReason.value))
    const fromName = store.getStaffName(transRow.value.staffId)
    const toName = store.getStaffName(transTarget.value)
    transRow.value.staffId = transTarget.value
    transRow.value.transferLog.push(`${fromName}→${toName}（${transReason.value}）`)
    store.logAudit('转派人工咨询工单', `工单#${transRow.value.id} ${fromName}->${toName}`)
    ElMessage.success(`工单已转派给 ${toName}`)
    showTrans.value = false
  } catch (e) { ElMessage.error(e.message) }
}
</script>
