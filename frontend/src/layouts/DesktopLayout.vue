<template>
  <div class="desk-shell">
    <aside class="desk-aside">
      <div class="desk-brand">
        <div class="desk-brand-title">重医附一院肠外科<br />造口术后随访系统</div>
        <div class="desk-brand-sub">
          {{ store.session.roleCode === 'admin' ? '管理端 Web · Element Plus 2' : '医护端 Web · Element Plus 2' }}
        </div>
      </div>

      <div class="desk-menu-scroll">
        <div v-for="grp in menuGroups" :key="grp.group">
          <div class="desk-group-title">{{ grp.group }}</div>
          <router-link
            v-for="item in grp.items"
            :key="item.path"
            :to="item.path"
            class="desk-nav-item"
            :class="{ active: route.path === item.path }"
          >
            <span>{{ item.label }}</span>
            <span class="desk-nav-code">{{ item.code }}</span>
          </router-link>
        </div>
      </div>
    </aside>

    <div class="desk-main">
      <header class="desk-topbar">
        <div style="display:flex;align-items:center;gap:10px;">
          <el-tag type="primary" effect="dark">{{ route.meta.code || 'WEB' }}</el-tag>
          <strong style="font-size:15px;color:#153654;">{{ route.meta.title }}</strong>
          <el-tag size="small" type="success" effect="plain">单院单科室试点 · 肠外科</el-tag>
        </div>

        <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap;">
          <el-dropdown @command="quickSwitch">
            <el-button size="small" plain type="primary">
              快速切换演示角色 <el-icon class="el-icon--right"><ArrowDown /></el-icon>
            </el-button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="admin">管理端 · 张敏（科室负责人）</el-dropdown-item>
                <el-dropdown-item command="nurse_wang">医护端 · 王琳（主管护师）</el-dropdown-item>
                <el-dropdown-item command="nurse_chen">医护端 · 陈静（同科非负责/专项授权测试）</el-dropdown-item>
                <el-dropdown-item command="patient_li" divided>患者端 H5 · 李明（Vant 4）</el-dropdown-item>
                <el-dropdown-item command="scan">体验 P-02 首次扫码绑定激活</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>

          <el-button size="small" plain @click="handleRefreshOrOfflineReset">
            {{ isBackendConnected ? '刷新同步' : '重置演示数据' }}
          </el-button>
          <el-button
            v-if="isBackendConnected && store.session.roleCode === 'admin'"
            size="small"
            type="warning"
            plain
            :loading="resettingDb"
            @click="handleResetDatabase"
          >
            重置数据库
          </el-button>
          <span style="font-size:13px;color:#34495e;">{{ store.session.displayName }}</span>
          <el-button size="small" type="danger" plain @click="handleLogout">退出</el-button>
        </div>
      </header>

      <main class="desk-content">
        <router-view />
      </main>
    </div>

    <el-dialog v-model="showResetDialog" title="重置实训演示数据库" width="460px">
      <div style="line-height:1.7;color:#34495e;font-size:13.5px;">
        将自动重新导入 <code>db/init.sql</code> 与 <code>db/patch_demo_data.sql</code>，把本机 MySQL 35 张表全部恢复为干净的初始演示数据（测试期间新建的工单、转派记录与问卷都会被清空）。确定继续吗？
      </div>
      <template #footer>
        <el-button @click="showResetDialog = false">取消</el-button>
        <el-button type="warning" :loading="resettingDb" @click="confirmResetDatabase">确认重导 SQL</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAppStore } from '../stores/appStore'
import { backendApi, hasBackendAuth } from '../api/client'
import { performUnifiedLogin, performUnifiedLogout, homeRouteForRole } from '../api/authHelper'

const route = useRoute()
const router = useRouter()
const store = useAppStore()
const resettingDb = ref(false)
const showResetDialog = ref(false)
const isBackendConnected = computed(() => {
  void store.session.userId
  void store.session.roleCode
  return Boolean(store.session.loggedIn) && hasBackendAuth()
})

const nurseMenus = [
  {
    group: '工作台与患者绑定',
    items: [
      { path: '/nurse/workbench', label: '工作台', code: 'P-11' },
      { path: '/nurse/patients', label: '患者列表', code: 'P-12' },
      { path: '/nurse/patient-detail', label: '患者档案', code: 'P-13' },
    ]
  },
  {
    group: '评估、手术与宣教',
    items: [
      { path: '/nurse/assessment', label: '访前评估', code: 'P-14' },
      { path: '/nurse/surgery', label: '手术登记', code: 'P-15' },
      { path: '/nurse/teaching', label: '出院宣教', code: 'P-16' },
    ]
  },
  {
    group: '随访排期与量表执行',
    items: [
      { path: '/nurse/plan-gen', label: '生成随访计划', code: 'P-17' },
      { path: '/nurse/followups', label: '随访列表', code: 'P-18' },
      { path: '/nurse/execute', label: '执行随访', code: 'P-19' },
      { path: '/nurse/scales', label: '填写量表', code: 'P-20' },
    ]
  },
  {
    group: '咨询、评价与个人中心',
    items: [
      { path: '/nurse/tickets', label: '咨询待办', code: 'P-21' },
      { path: '/nurse/survey-send', label: '发放满意度问卷', code: 'P-22' },
      { path: '/nurse/report-gen', label: '生成康复报告', code: 'P-23' },
      { path: '/nurse/profile', label: '个人中心与二维码', code: '我的' },
    ]
  },
]

const adminMenus = [
  {
    group: '身份与单院组织',
    items: [
      { path: '/admin/departments', label: '科室管理', code: 'P-24' },
      { path: '/admin/staff', label: '医护管理与二维码', code: 'P-25' },
      { path: '/admin/users', label: '用户管理', code: 'P-26' },
      { path: '/admin/patients', label: '患者档案总览', code: 'P-12' },
      { path: '/admin/roles', label: '角色与授权', code: 'P-27' },
      { path: '/admin/dict-audit', label: '字典与日志', code: 'P-28' },
    ]
  },
  {
    group: '随访计划、量表与宣教',
    items: [
      { path: '/admin/bind-approval', label: '绑定审批', code: 'P-29' },
      { path: '/admin/monitor', label: '计划/记录与监控', code: 'P-30' },
      { path: '/admin/scale-design', label: '量表与题目管理', code: 'P-31' },
      { path: '/admin/education-mgr', label: '宣教维护与推送', code: 'P-32' },
    ]
  },
  {
    group: 'AI 医患沟通治理中心',
    items: [
      { path: '/admin/knowledge', label: '大模型与知识库', code: 'P-33' },
      { path: '/admin/prompts', label: '提示词与调试台', code: 'P-34' },
      { path: '/admin/ticket-transfer', label: '人工咨询转派', code: 'P-35' },
    ]
  },
  {
    group: '活动与满意度调查',
    items: [
      { path: '/admin/activities', label: '公益活动与成果', code: 'P-36' },
      { path: '/admin/survey-design', label: '问卷与题目管理', code: 'P-37' },
      { path: '/admin/survey-stats', label: '满意度回收统计', code: 'P-38' },
    ]
  },
]

const menuGroups = computed(() => (store.session.roleCode === 'admin' ? adminMenus : nurseMenus))

async function quickSwitch(cmd) {
  if (cmd === 'scan') {
    router.push('/scan-bind')
    return
  }
  const res = await performUnifiedLogin(store, cmd, '123456')
  if (res.ok) {
    ElMessage.success(`已切换至：${res.displayName}`)
    router.push(homeRouteForRole(res.roleCode))
  } else {
    ElMessage.error(res.msg || '切换角色失败')
  }
}

function handleRefreshOrOfflineReset() {
  if (hasBackendAuth()) {
    // 后端在线模式：清本地旧缓存并刷新当前页面从真实 MySQL 重新拉取，不删库、不破坏登录态
    store.resetDemo()
    window.location.reload()
    return
  }
  store.resetDemo()
  ElMessage.success('离线演示数据已恢复至初始状态')
}

function handleResetDatabase() {
  showResetDialog.value = true
}

async function confirmResetDatabase() {
  resettingDb.value = true
  try {
    await backendApi.resetDemoDatabase()
    // 整库重置后 t_session 也会被清空，自动为当前管理员窗口无缝续签新令牌，避免触发 401
    const relogin = await performUnifiedLogin(store, 'admin', '123456')
    store.resetDemo()
    showResetDialog.value = false
    if (relogin.ok) {
      ElMessage.success('MySQL 数据库已自动重导恢复至初始状态，正在刷新页面...')
      setTimeout(() => window.location.reload(), 300)
    } else {
      ElMessage.success('MySQL 数据库已恢复至初始状态，请重新登录')
      router.replace('/login')
    }
  } catch (e) {
    ElMessage.error(e.message || '自动重导数据库失败')
  } finally {
    resettingDb.value = false
  }
}

async function handleLogout() {
  await performUnifiedLogout(store, router)
}
</script>
