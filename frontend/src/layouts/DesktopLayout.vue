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

          <el-button size="small" plain @click="handleReset">重置演示数据</el-button>
          <span style="font-size:13px;color:#34495e;">{{ store.session.displayName }}</span>
          <el-button size="small" type="danger" plain @click="handleLogout">退出</el-button>
        </div>
      </header>

      <main class="desk-content">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAppStore } from '../stores/appStore'
import { backendApi, setSavedToken } from '../api/client'

const route = useRoute()
const router = useRouter()
const store = useAppStore()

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
    group: '咨询与阶段评价',
    items: [
      { path: '/nurse/tickets', label: '咨询待办', code: 'P-21' },
      { path: '/nurse/survey-send', label: '发放满意度问卷', code: 'P-22' },
      { path: '/nurse/report-gen', label: '生成康复报告', code: 'P-23' },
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
  const isLocal = ['localhost', '127.0.0.1'].includes(window.location.hostname)
  if (isLocal || import.meta.env.VITE_API_BASE) {
    try {
      const remote = await backendApi.login(cmd, '123456')
      setSavedToken(remote.token)
      const pf = remote.profile || {}
      const roleCode = pf.scope === 2 ? 'admin' : (pf.scope === 1 ? 'nurse' : 'patient')
      store.session = {
        loggedIn: true,
        userId: pf.userId,
        username: pf.username || cmd,
        roleCode,
        roleName: pf.roleName || '',
        displayName: pf.displayName || cmd,
        staffId: pf.staffId || null,
        patientId: pf.patientId || null,
        largeFont: store.session.largeFont || false,
      }
      store.persist()
      ElMessage.success(`已切换至：${store.session.displayName}`)
      if (roleCode === 'admin') router.push('/admin/monitor')
      else if (roleCode === 'nurse') router.push('/nurse/workbench')
      else router.push('/patient/home')
      return
    } catch {
      setSavedToken('')
    }
  }
  const res = store.login(cmd, '123456')
  if (res.ok) {
    ElMessage.success(`已切换至：${store.session.displayName}`)
    if (res.roleCode === 'admin') router.push('/admin/monitor')
    else if (res.roleCode === 'nurse') router.push('/nurse/workbench')
    else router.push('/patient/home')
  }
}

function handleReset() {
  const curUser = store.session.username
  store.resetDemo()
  if (curUser) store.login(curUser, '123456')
  ElMessage.success('演示数据已恢复至初始状态')
}

async function handleLogout() {
  try { await backendApi.logout() } catch {}
  setSavedToken('')
  store.logout()
  router.push('/login')
}
</script>
