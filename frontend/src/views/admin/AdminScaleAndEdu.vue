<template>
  <div>
    <!-- P-31 量表管理与量表题目管理（课次 11-1 / 11-2） -->
    <div v-if="tab === 'scale'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>临床随访量表与题目管理 <el-tag size="small">P-31 · 课次 11-1 / 11-2</el-tag></h2>
          <p>支持新建/启停随访量表模板，点击「题目管理」维护该量表下的完整问题清单（题号、维度、题干、题型/分值）</p>
        </div>
        <el-button type="primary" size="small" @click="openNewScale">新建量表模板</el-button>
      </div>

      <el-table :data="store.scales" border stripe>
        <el-table-column prop="code" label="编码" width="70" />
        <el-table-column prop="name" label="量表名称" width="250" />
        <el-table-column label="版本" width="75"><template #default="{ row }"><el-tag size="small">v{{ row.version }}</el-tag></template></el-table-column>
        <el-table-column label="题目数" width="80"><template #default="{ row }">{{ (row.items || []).length }} 题</template></el-table-column>
        <el-table-column label="计分模式" width="115">
          <template #default="{ row }"><el-tag size="small" :type="row.scorable ? 'success' : 'warning'">{{ row.scorable ? '分维度计分' : '定性不算分' }}</el-tag></template>
        </el-table-column>
        <el-table-column label="开启状态" width="95">
          <template #default="{ row }">
            <el-switch :model-value="row.status !== '已停用' && row.status !== 0" @change="(val) => toggleScaleStatus(row, val)" />
          </template>
        </el-table-column>
        <el-table-column prop="desc" label="临床规则说明" min-width="180" />
        <el-table-column label="操作" width="210">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="openItemsDrawer(row)">题目管理</el-button>
            <el-button size="small" type="success" link @click="bumpScale(row)">发布新版本</el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- 新建量表弹窗 -->
      <el-dialog v-model="showNewScale" title="新建随访量表模板" width="480px">
        <el-form :model="scaleForm" label-width="90px">
          <el-form-item label="量表编码" required><el-input v-model="scaleForm.code" placeholder="如 06" /></el-form-item>
          <el-form-item label="量表名称" required><el-input v-model="scaleForm.name" placeholder="如 06 造口并发症专项随访量表" /></el-form-item>
          <el-form-item label="计分模式">
            <el-radio-group v-model="scaleForm.scorable">
              <el-radio :value="true">分维度计分</el-radio>
              <el-radio :value="false">定性评估不算分</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="规则说明"><el-input v-model="scaleForm.desc" type="textarea" rows="2" /></el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showNewScale = false">取消</el-button>
          <el-button type="primary" @click="saveNewScale">创建量表</el-button>
        </template>
      </el-dialog>

      <!-- 量表题目管理抽屉（课次 11-2） -->
      <el-drawer v-model="showItems" :title="`量表题目管理 · ${activeScale?.name || ''}`" size="58%">
        <template v-if="activeScale">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
            <span style="font-size:13px;color:#5b7085;">
              当前版本：v{{ activeScale.version }} ｜ 计分模式：{{ activeScale.scorable ? '定量分维计分' : '定性表不算分' }}
            </span>
            <el-button type="primary" size="small" @click="openAddQuestion">新增题目</el-button>
          </div>
          <el-table :data="activeScale.items" border size="small" stripe>
            <el-table-column prop="qid" label="题号" width="75" />
            <el-table-column prop="dim" label="所属维度" width="130" />
            <el-table-column prop="text" label="题目内容" />
            <el-table-column label="题型 / 分值" width="115">
              <template #default="{ row }">{{ row.type === 'bool' ? '是非定性题' : `Likert 0–${row.max || 4}分` }}</template>
            </el-table-column>
            <el-table-column label="操作" width="120">
              <template #default="{ row, $index }">
                <el-button size="small" link type="primary" @click="editQuestion(row, $index)">编辑</el-button>
                <el-button size="small" link type="danger" @click="deleteQuestion($index)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </template>
      </el-drawer>

      <el-dialog v-model="showQDialog" :title="editQIdx >= 0 ? '编辑量表题目' : '新增量表题目'" width="460px">
        <el-form :model="qForm" label-width="85px">
          <el-form-item label="题号" required><el-input v-model="qForm.qid" placeholder="如 A3" /></el-form-item>
          <el-form-item label="所属维度" required><el-input v-model="qForm.dim" placeholder="如 操作技能" /></el-form-item>
          <el-form-item label="题干内容" required><el-input v-model="qForm.text" type="textarea" rows="2" /></el-form-item>
          <el-form-item label="题型">
            <el-radio-group v-model="qForm.type">
              <el-radio value="score">评分题</el-radio>
              <el-radio value="bool">是非定性题</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item v-if="qForm.type === 'score'" label="最高分值">
            <el-input-number v-model="qForm.max" :min="1" :max="10" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showQDialog = false">取消</el-button>
          <el-button type="primary" @click="saveQuestion">保存题目</el-button>
        </template>
      </el-dialog>
    </div>

    <!-- P-32 宣教知识维护与内容推送（课次 12-3） -->
    <div v-else class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>宣教资料维护与内容推送 <el-tag size="small">P-32 · 课次 12-3</el-tag></h2>
          <p>支持新建/编辑草稿、审核发布、撤回及定向推送至患者端 H5，实时查看推送与患者阅读状态</p>
        </div>
        <div style="display:flex;gap:8px;">
          <el-button size="small" plain @click="showPushHistory = true">推送记录（{{ store.pushes.length }}）</el-button>
          <el-button type="primary" size="small" @click="openNewArt">新建宣教资料</el-button>
        </div>
      </div>

      <el-table :data="store.articles" border stripe>
        <el-table-column prop="title" label="宣教标题" />
        <el-table-column prop="topic" label="分类主题" width="110" />
        <el-table-column label="私有附件" width="180">
          <template #default="{ row }">
            <el-button v-if="row.attachmentName" size="small" link type="success" @click="ElMessage.success('受权预览下载：' + row.attachmentName)">{{ row.attachmentName }}</el-button>
            <span v-else style="color:#99aabb;">无</span>
          </template>
        </el-table-column>
        <el-table-column label="审核状态" width="95">
          <template #default="{ row }"><el-tag :type="row.status === '已发布' ? 'success' : row.status === '草稿' ? 'warning' : 'info'">{{ row.status }}</el-tag></template>
        </el-table-column>
        <el-table-column label="操作" width="240">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="openEditArt(row)">编辑</el-button>
            <el-button v-if="row.status !== '已发布'" size="small" type="success" link @click="setArtStatus(row, '已发布')">发布</el-button>
            <el-button v-if="row.status === '已发布'" size="small" type="warning" link @click="openPush(row)">定向推送</el-button>
            <el-button v-if="row.status === '已发布'" size="small" type="danger" link @click="setArtStatus(row, '已撤回')">撤回</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-dialog v-model="showArt" :title="editingArt ? '编辑宣教资料' : '新建宣教资料草稿（IF-60）'" width="520px">
        <el-form :model="artForm" label-width="85px">
          <el-form-item label="资料标题" required><el-input v-model="artForm.title" /></el-form-item>
          <el-form-item label="分类主题"><el-input v-model="artForm.topic" /></el-form-item>
          <el-form-item label="正文内容" required><el-input v-model="artForm.body" type="textarea" rows="4" /></el-form-item>
          <el-form-item label="私有附件"><el-input v-model="artForm.attachmentName" placeholder="如：造口居家护理图谱.pdf" /></el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showArt = false">取消</el-button>
          <el-button type="primary" @click="saveArt">保存资料</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="showPushDlg" title="定向推送宣教资料给患者" width="440px">
        <el-form label-width="85px">
          <el-form-item label="宣教资料"><strong>{{ pushArticleRow?.title }}</strong></el-form-item>
          <el-form-item label="目标患者">
            <el-select v-model="pushPatientId" style="width:100%;">
              <el-option v-for="p in store.patients" :key="p.id" :label="`${p.fileNo} · ${p.name}`" :value="p.id" />
            </el-select>
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showPushDlg = false">取消</el-button>
          <el-button type="primary" @click="doPush">确认推送</el-button>
        </template>
      </el-dialog>

      <el-drawer v-model="showPushHistory" title="宣教内容推送与阅读记录" size="48%">
        <el-table :data="store.pushes" border size="small">
          <el-table-column label="宣教资料">
            <template #default="{ row }">{{ store.articles.find(a => a.id === row.articleId)?.title || ('资料#' + row.articleId) }}</template>
          </el-table-column>
          <el-table-column label="接收患者" width="100">
            <template #default="{ row }">{{ store.getPatientById(row.patientId)?.name }}</template>
          </el-table-column>
          <el-table-column prop="pushedAt" label="推送时间" width="145" />
          <el-table-column label="阅读状态" width="120">
            <template #default="{ row }">
              <el-tag size="small" :type="row.readAt ? 'success' : 'info'">{{ row.readAt ? '已读' : '未读' }}</el-tag>
            </template>
          </el-table-column>
        </el-table>
      </el-drawer>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { useAppStore } from '../../stores/appStore'
import { backendApi, syncIfConnected, safeParseJson } from '../../api/client'

const props = defineProps({ tab: { type: String, default: 'scale' } })
const store = useAppStore()

// Scale & items state
const showNewScale = ref(false)
const scaleForm = reactive({ code: '06', name: '', scorable: true, desc: '' })
const showItems = ref(false)
const activeScale = ref(null)
const showQDialog = ref(false)
const editQIdx = ref(-1)
const qForm = reactive({ qid: '', dim: '', text: '', type: 'score', max: 4 })

// Article & push state
const showArt = ref(false)
const editingArt = ref(null)
const artForm = reactive({ title: '', topic: '造口护理', body: '', attachmentName: '' })
const showPushDlg = ref(false)
const pushArticleRow = ref(null)
const pushPatientId = ref(1)
const showPushHistory = ref(false)

async function loadTab(tabName) {
  try {
    if (tabName === 'scale') {
      const r = await syncIfConnected(() => backendApi.listScales())
      if (r.synced && Array.isArray(r.data) && r.data.length > 0) {
        store.scales = r.data.map(sc => {
          const rules = safeParseJson(sc.rules, {})
          const items = safeParseJson(sc.items, [])
          return {
            id: sc.id,
            code: sc.code,
            version: Number(sc.version) || sc.version,
            name: sc.name,
            scorable: !!rules.scorable,
            status: sc.status === 1 ? '已发布' : '已停用',
            desc: rules.note || (rules.scorable ? `分维度独立计分（量程 ${rules.scale || '0-4'}），严禁跨表累加` : '定性评估表不算分'),
            items: Array.isArray(items) ? items : [],
          }
        })
      }
    } else {
      const [rArt, rPush] = await Promise.all([
        syncIfConnected(() => backendApi.listArticles()),
        syncIfConnected(() => backendApi.listPushes()),
      ])
      if (rArt.synced && Array.isArray(rArt.data) && rArt.data.length > 0) {
        const stMap = { 0: '草稿', 1: '已发布', 2: '已撤回' }
        store.articles = rArt.data.map(a => ({
          id: a.id,
          title: a.title,
          topic: a.topic,
          body: a.body,
          status: stMap[a.state] || '草稿',
          attachmentName: '',
          updatedAt: String(a.updatedAt || '').replace('T', ' ').slice(0, 16),
        }))
      }
      if (rPush.synced && Array.isArray(rPush.data)) {
        store.pushes = rPush.data.map(p => ({
          id: p.id,
          articleId: p.articleId,
          patientId: p.patientId,
          staffId: p.staffId,
          pushedAt: String(p.createdAt || '').replace('T', ' ').slice(0, 16),
          readAt: p.readAt ? String(p.readAt).replace('T', ' ').slice(0, 16) : '',
        }))
      }
    }
  } catch {}
}

watch(() => props.tab, (t) => loadTab(t), { immediate: true })

function openNewScale() {
  Object.assign(scaleForm, { code: `0${store.scales.length + 1}`, name: '', scorable: true, desc: '' })
  showNewScale.value = true
}

async function saveNewScale() {
  if (!scaleForm.code.trim() || !scaleForm.name.trim()) { ElMessage.warning('编码与名称必填'); return }
  const rulesObj = { scorable: scaleForm.scorable, crossSum: false }
  try {
    const r = await syncIfConnected(() => backendApi.createScale({
      code: scaleForm.code.trim(), version: '1', name: scaleForm.name.trim(),
      itemsJson: '[]', rulesJson: JSON.stringify(rulesObj)
    }))
    store.scales.push({
      id: r.synced ? r.data.id : Date.now(),
      code: scaleForm.code.trim(), version: 1, name: scaleForm.name.trim(),
      scorable: scaleForm.scorable, status: '已发布', desc: scaleForm.desc || '本科室自定义随访量表', items: []
    })
    store.logAudit('新建随访量表模板', scaleForm.name.trim())
    ElMessage.success('量表已创建，可点击「题目管理」添加问题清单')
    showNewScale.value = false
  } catch (e) { ElMessage.error(e.message) }
}

async function toggleScaleStatus(row, enabled) {
  try {
    await syncIfConnected(() => backendApi.updateScale(row.id, { status: enabled ? 1 : 0 }))
    row.status = enabled ? '已发布' : '已停用'
    store.logAudit('切换量表启用状态', `${row.name} -> ${row.status}`)
    ElMessage.success(`量表已${enabled ? '启用' : '停用'}`)
  } catch (e) { ElMessage.error(e.message) }
}

function openItemsDrawer(row) {
  activeScale.value = row
  showItems.value = true
}

function openAddQuestion() {
  editQIdx.value = -1
  const nextNo = (activeScale.value?.items?.length || 0) + 1
  Object.assign(qForm, { qid: `Q${nextNo}`, dim: '造口护理', text: '', type: activeScale.value?.scorable ? 'score' : 'bool', max: 4 })
  showQDialog.value = true
}

function editQuestion(row, idx) {
  editQIdx.value = idx
  Object.assign(qForm, { qid: row.qid, dim: row.dim, text: row.text, type: row.type === 'bool' ? 'bool' : 'score', max: row.max || 4 })
  showQDialog.value = true
}

async function persistActiveScaleItems() {
  if (!activeScale.value) return
  try {
    await syncIfConnected(() => backendApi.updateScale(activeScale.value.id, {
      itemsJson: JSON.stringify(activeScale.value.items)
    }))
    store.persist()
  } catch (e) { ElMessage.error(e.message) }
}

async function saveQuestion() {
  if (!qForm.qid.trim() || !qForm.text.trim()) { ElMessage.warning('题号和题干必填'); return }
  const item = qForm.type === 'bool'
    ? { qid: qForm.qid.trim(), dim: qForm.dim.trim() || '综合', text: qForm.text.trim(), type: 'bool' }
    : { qid: qForm.qid.trim(), dim: qForm.dim.trim() || '综合', text: qForm.text.trim(), max: qForm.max }
  if (editQIdx.value >= 0) activeScale.value.items[editQIdx.value] = item
  else activeScale.value.items.push(item)
  await persistActiveScaleItems()
  store.logAudit('维护量表题目', `${activeScale.value.name} · ${item.qid}`)
  ElMessage.success('题目已保存')
  showQDialog.value = false
}

async function deleteQuestion(idx) {
  const removed = activeScale.value.items.splice(idx, 1)[0]
  await persistActiveScaleItems()
  store.logAudit('删除量表题目', `${activeScale.value.name} · ${removed?.qid}`)
  ElMessage.warning('题目已移除')
}

async function bumpScale(row) {
  const nextVer = (Number(row.version) || 1) + 1
  try {
    const r = await syncIfConnected(() => backendApi.createScale({
      code: String(row.code),
      version: String(nextVer),
      name: row.name,
      itemsJson: JSON.stringify(row.items || []),
      rulesJson: JSON.stringify({ scorable: !!row.scorable, crossSum: false, note: row.desc || '' }),
    }))
    if (r.synced) {
      await loadTab('scale')
    } else {
      row.version = nextVer
    }
    store.logAudit('发布量表新版本', `${row.name} -> v${nextVer}`)
    ElMessage.success(`已发布 ${row.name} v${nextVer}，历史记录保持原版不变`)
  } catch (e) { ElMessage.error(e.message) }
}

function openNewArt() {
  editingArt.value = null
  Object.assign(artForm, { title: '', topic: '造口护理', body: '', attachmentName: '' })
  showArt.value = true
}

function openEditArt(row) {
  editingArt.value = row
  Object.assign(artForm, { title: row.title, topic: row.topic, body: row.body, attachmentName: row.attachmentName || '' })
  showArt.value = true
}

async function saveArt() {
  if (!artForm.title.trim() || !artForm.body.trim()) { ElMessage.warning('标题和正文必填'); return }
  try {
    if (editingArt.value) {
      await syncIfConnected(() => backendApi.updateArticle(editingArt.value.id, {
        topic: artForm.topic, title: artForm.title, body: artForm.body
      }))
      Object.assign(editingArt.value, { ...artForm, updatedAt: '2026-12-31 09:20' })
      store.logAudit('编辑宣教资料', artForm.title)
      ElMessage.success('宣教资料已更新')
    } else {
      const r = await syncIfConnected(() => backendApi.createArticle({
        topic: artForm.topic, title: artForm.title, body: artForm.body, state: 0
      }))
      store.articles.unshift({ id: r.synced ? r.data.id : Date.now(), ...artForm, status: '草稿', updatedAt: '2026-12-31 09:20' })
      store.logAudit('新建宣教资料草稿', artForm.title)
      ElMessage.success('草稿已保存，请审核发布后推送给患者')
    }
    showArt.value = false
  } catch (e) { ElMessage.error(e.message) }
}

async function setArtStatus(row, st) {
  const num = st === '已发布' ? 1 : (st === '草稿' ? 0 : 2)
  try {
    await syncIfConnected(() => backendApi.updateArticleState(row.id, num))
    row.status = st
    store.logAudit(st === '已发布' ? '审核发布宣教资料' : '撤回宣教资料', row.title)
    ElMessage.success(`资料《${row.title}》状态已更新为：${st}`)
  } catch (e) { ElMessage.error(e.message) }
}

function openPush(row) {
  pushArticleRow.value = row
  pushPatientId.value = store.patients[0]?.id || 1
  showPushDlg.value = true
}

async function doPush() {
  if (!pushArticleRow.value) return
  try {
    const r = await syncIfConnected(() => backendApi.pushArticle(pushArticleRow.value.id, pushPatientId.value))
    store.pushes.unshift({
      id: r.synced ? r.data.id : Date.now(), articleId: pushArticleRow.value.id, patientId: pushPatientId.value,
      staffId: 1, pushedAt: '2026-12-31 09:25', readAt: ''
    })
    store.logAudit('定向推送宣教资料', `${pushArticleRow.value.title} -> 患者#${pushPatientId.value}`)
    ElMessage.success('已定向推送至患者端 H5（P-05）')
    showPushDlg.value = false
  } catch (e) { ElMessage.error(e.message) }
}
</script>
