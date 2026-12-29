<template>
  <div>
    <!-- P-31 量表设计 -->
    <div v-if="tab === 'scale'" class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>临床随访量表版本设计 <el-tag size="small">P-31 · IF-36 / IF-59</el-tag></h2>
          <p>维护 01–05 套独立造口随访量表；发布新版本冻结题目与计分规则，历史记录始终引用原版</p>
        </div>
      </div>

      <el-table :data="store.scales" border stripe>
        <el-table-column prop="code" label="编码" width="70" />
        <el-table-column prop="name" label="量表名称" width="270" />
        <el-table-column label="当前版本" width="90"><template #default="{ row }"><el-tag>v{{ row.version }}</el-tag></template></el-table-column>
        <el-table-column label="计分模式" width="130">
          <template #default="{ row }"><el-tag :type="row.scorable ? 'success' : 'warning'">{{ row.scorable ? '分维度计分' : '定性不算分' }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="desc" label="临床规则与计分说明" />
        <el-table-column label="操作" width="140">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="bumpScale(row)">发布新版本(IF-59)</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- P-32 宣教管理 -->
    <div v-else class="page-card">
      <div class="page-header-row">
        <div class="page-title-block">
          <h2>宣教资料与私有附件管理 <el-tag size="small">P-32 · IF-28 / IF-60 / IF-61 / IF-62 / IF-76</el-tag></h2>
          <p>支持新建/编辑草稿、审核发布与撤回；附件存私有目录，经受权接口下载预览</p>
        </div>
        <el-button type="primary" size="small" @click="openNewArt">新建宣教资料</el-button>
      </div>

      <el-table :data="store.articles" border stripe>
        <el-table-column prop="title" label="宣教标题" />
        <el-table-column prop="topic" label="分类主题" width="110" />
        <el-table-column label="私有附件" width="190">
          <template #default="{ row }">
            <el-button v-if="row.attachmentName" size="small" link type="success" @click="ElMessage.success('受权预览下载：' + row.attachmentName)">{{ row.attachmentName }}</el-button>
            <span v-else style="color:#99aabb;">无</span>
          </template>
        </el-table-column>
        <el-table-column label="审核状态" width="95">
          <template #default="{ row }"><el-tag :type="row.status === '已发布' ? 'success' : row.status === '草稿' ? 'warning' : 'info'">{{ row.status }}</el-tag></template>
        </el-table-column>
        <el-table-column label="操作" width="180">
          <template #default="{ row }">
            <el-button v-if="row.status !== '已发布'" size="small" type="success" link @click="setArtStatus(row, '已发布')">审核发布</el-button>
            <el-button v-if="row.status === '已发布'" size="small" type="danger" link @click="setArtStatus(row, '已撤回')">撤回</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-dialog v-model="showArt" title="保存宣教资料草稿（IF-60）" width="520px">
        <el-form :model="artForm" label-width="85px">
          <el-form-item label="资料标题" required><el-input v-model="artForm.title" /></el-form-item>
          <el-form-item label="分类主题"><el-input v-model="artForm.topic" /></el-form-item>
          <el-form-item label="正文内容" required><el-input v-model="artForm.body" type="textarea" rows="4" /></el-form-item>
          <el-form-item label="私有附件"><el-input v-model="artForm.attachmentName" placeholder="如：造口居家护理图谱.pdf" /></el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="showArt = false">取消</el-button>
          <el-button type="primary" @click="saveArt">保存草稿</el-button>
        </template>
      </el-dialog>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { ElMessage } from 'element-plus'
import { useAppStore } from '../../stores/appStore'

defineProps({ tab: { type: String, default: 'scale' } })
const store = useAppStore()
const showArt = ref(false)
const artForm = reactive({ title: '', topic: '造口护理', body: '', attachmentName: '' })

function bumpScale(row) {
  row.version += 1
  store.logAudit('发布量表新版本', `${row.name} -> v${row.version}`)
  ElMessage.success(`已发布 ${row.name} v${row.version}，历史记录保持原版不变`)
}
function openNewArt() {
  Object.assign(artForm, { title: '', topic: '造口护理', body: '', attachmentName: '' })
  showArt.value = true
}
function saveArt() {
  if (!artForm.title || !artForm.body) { ElMessage.warning('标题和正文必填'); return }
  store.articles.unshift({ id: Date.now(), ...artForm, status: '草稿', updatedAt: '2026-12-29 11:10' })
  store.logAudit('新建宣教资料草稿', artForm.title)
  ElMessage.success('草稿已保存，请审核发布后推送给患者')
  showArt.value = false
}
function setArtStatus(row, st) {
  row.status = st
  store.logAudit(st === '已发布' ? '审核发布宣教资料' : '撤回宣教资料', row.title)
  ElMessage.success(`资料《${row.title}》状态已更新为：${st}`)
}
</script>
