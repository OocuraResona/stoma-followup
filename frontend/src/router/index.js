import { createRouter, createWebHashHistory } from 'vue-router'
import { useAppStore } from '../stores/appStore'

import LoginView from '../views/LoginView.vue'
import ScanBindView from '../views/ScanBindView.vue'
import DesktopLayout from '../layouts/DesktopLayout.vue'
import PatientH5Layout from '../layouts/PatientH5Layout.vue'

// Patient H5 (P-03..P-10)
import PatientHome from '../views/patient/PatientHome.vue'
import PatientFollowups from '../views/patient/PatientFollowups.vue'
import PatientEducation from '../views/patient/PatientEducation.vue'
import PatientAiQa from '../views/patient/PatientAiQa.vue'
import PatientTickets from '../views/patient/PatientTickets.vue'
import PatientActivities from '../views/patient/PatientActivities.vue'
import PatientSurvey from '../views/patient/PatientSurvey.vue'
import PatientReport from '../views/patient/PatientReport.vue'
import PatientProfile from '../views/patient/PatientProfile.vue'

// Nurse Desktop Web (P-11..P-23 + 个人中心)
import NurseWorkbench from '../views/nurse/NurseWorkbench.vue'
import NursePatients from '../views/nurse/NursePatients.vue'
import NursePreVisit from '../views/nurse/NursePreVisit.vue'
import NursePlanGen from '../views/nurse/NursePlanGen.vue'
import NurseFollowupList from '../views/nurse/NurseFollowupList.vue'
import NurseExecute from '../views/nurse/NurseExecute.vue'
import NurseTickets from '../views/nurse/NurseTickets.vue'
import NurseSurveyAndReport from '../views/nurse/NurseSurveyAndReport.vue'
import NurseProfile from '../views/nurse/NurseProfile.vue'

// Admin Desktop Web (P-24..P-38)
import AdminOrgAuth from '../views/admin/AdminOrgAuth.vue'
import AdminPatients from '../views/admin/AdminPatients.vue'
import AdminBindAndMonitor from '../views/admin/AdminBindAndMonitor.vue'
import AdminScaleAndEdu from '../views/admin/AdminScaleAndEdu.vue'
import AdminAiAndTransfer from '../views/admin/AdminAiAndTransfer.vue'
import AdminActivityAndSurvey from '../views/admin/AdminActivityAndSurvey.vue'

const routes = [
  { path: '/', redirect: '/login' },
  { path: '/login', name: 'P-01', component: LoginView, meta: { public: true, title: '登录与退出 · P-01' } },
  { path: '/scan-bind', name: 'P-02', component: ScanBindView, meta: { public: true, title: '首次扫码绑定 · P-02' } },

  // Patient H5 (Vant 4)
  {
    path: '/patient',
    component: PatientH5Layout,
    meta: { role: 'patient' },
    children: [
      { path: '', redirect: '/patient/home' },
      { path: 'home', name: 'P-03', component: PatientHome, meta: { title: '首页 · P-03' } },
      { path: 'followups', name: 'P-04', component: PatientFollowups, meta: { title: '我的随访 · P-04' } },
      { path: 'education', name: 'P-05', component: PatientEducation, meta: { title: '宣教资料 · P-05' } },
      { path: 'ai-qa', name: 'P-06', component: PatientAiQa, meta: { title: '智能问答 · P-06' } },
      { path: 'tickets', name: 'P-07', component: PatientTickets, meta: { title: '人工咨询 · P-07' } },
      { path: 'activities', name: 'P-08', component: PatientActivities, meta: { title: '公益活动 · P-08' } },
      { path: 'survey', name: 'P-09', component: PatientSurvey, meta: { title: '填写满意度问卷 · P-09' } },
      { path: 'report', name: 'P-10', component: PatientReport, meta: { title: '康复报告 · P-10' } },
      { path: 'profile', name: 'PatientProfile', component: PatientProfile, meta: { title: '个人中心 · 我的' } },
    ]
  },

  // Nurse Desktop Web (Element Plus 2.x)
  {
    path: '/nurse',
    component: DesktopLayout,
    meta: { role: 'nurse' },
    children: [
      { path: '', redirect: '/nurse/workbench' },
      { path: 'workbench', name: 'P-11', component: NurseWorkbench, meta: { title: '工作台', code: 'P-11' } },
      { path: 'patients', name: 'P-12', component: NursePatients, props: { mode: 'list' }, meta: { title: '患者列表', code: 'P-12' } },
      { path: 'patient-detail', name: 'P-13', component: NursePatients, props: { mode: 'detail' }, meta: { title: '患者档案', code: 'P-13' } },
      { path: 'assessment', name: 'P-14', component: NursePreVisit, props: { tab: 'assessment' }, meta: { title: '访前评估', code: 'P-14' } },
      { path: 'surgery', name: 'P-15', component: NursePreVisit, props: { tab: 'surgery' }, meta: { title: '手术登记', code: 'P-15' } },
      { path: 'teaching', name: 'P-16', component: NursePreVisit, props: { tab: 'teaching' }, meta: { title: '出院宣教', code: 'P-16' } },
      { path: 'plan-gen', name: 'P-17', component: NursePlanGen, meta: { title: '生成随访计划', code: 'P-17' } },
      { path: 'followups', name: 'P-18', component: NurseFollowupList, meta: { title: '随访列表', code: 'P-18' } },
      { path: 'execute', name: 'P-19', component: NurseExecute, props: { tab: 'execute' }, meta: { title: '执行随访', code: 'P-19' } },
      { path: 'scales', name: 'P-20', component: NurseExecute, props: { tab: 'scales' }, meta: { title: '填写量表', code: 'P-20' } },
      { path: 'tickets', name: 'P-21', component: NurseTickets, meta: { title: '咨询待办', code: 'P-21' } },
      { path: 'survey-send', name: 'P-22', component: NurseSurveyAndReport, props: { tab: 'survey' }, meta: { title: '发放满意度问卷', code: 'P-22' } },
      { path: 'report-gen', name: 'P-23', component: NurseSurveyAndReport, props: { tab: 'report' }, meta: { title: '生成康复报告', code: 'P-23' } },
      { path: 'profile', name: 'NurseProfile', component: NurseProfile, meta: { title: '个人中心与二维码', code: '个人中心' } },
    ]
  },

  // Admin Desktop Web (Element Plus 2.x — shared engineering, filtered menu)
  {
    path: '/admin',
    component: DesktopLayout,
    meta: { role: 'admin' },
    children: [
      { path: '', redirect: '/admin/monitor' },
      { path: 'departments', name: 'P-24', component: AdminOrgAuth, props: { tab: 'dept' }, meta: { title: '科室管理', code: 'P-24' } },
      { path: 'staff', name: 'P-25', component: AdminOrgAuth, props: { tab: 'staff' }, meta: { title: '医护管理与二维码', code: 'P-25' } },
      { path: 'users', name: 'P-26', component: AdminOrgAuth, props: { tab: 'users' }, meta: { title: '用户管理', code: 'P-26' } },
      { path: 'patients', name: 'AdminPatients', component: AdminPatients, meta: { title: '患者档案总览', code: 'P-12' } },
      { path: 'roles', name: 'P-27', component: AdminOrgAuth, props: { tab: 'roles' }, meta: { title: '角色与授权', code: 'P-27' } },
      { path: 'dict-audit', name: 'P-28', component: AdminOrgAuth, props: { tab: 'dict' }, meta: { title: '字典与日志', code: 'P-28' } },
      { path: 'bind-approval', name: 'P-29', component: AdminBindAndMonitor, props: { tab: 'approval' }, meta: { title: '绑定审批', code: 'P-29' } },
      { path: 'monitor', name: 'P-30', component: AdminBindAndMonitor, props: { tab: 'monitor' }, meta: { title: '任务监控', code: 'P-30' } },
      { path: 'scale-design', name: 'P-31', component: AdminScaleAndEdu, props: { tab: 'scale' }, meta: { title: '量表设计', code: 'P-31' } },
      { path: 'education-mgr', name: 'P-32', component: AdminScaleAndEdu, props: { tab: 'edu' }, meta: { title: '宣教管理', code: 'P-32' } },
      { path: 'knowledge', name: 'P-33', component: AdminAiAndTransfer, props: { tab: 'kb' }, meta: { title: '知识库审核', code: 'P-33' } },
      { path: 'prompts', name: 'P-34', component: AdminAiAndTransfer, props: { tab: 'prompt' }, meta: { title: '提示词管理', code: 'P-34' } },
      { path: 'ticket-transfer', name: 'P-35', component: AdminAiAndTransfer, props: { tab: 'transfer' }, meta: { title: '咨询转派', code: 'P-35' } },
      { path: 'activities', name: 'P-36', component: AdminActivityAndSurvey, props: { tab: 'activity' }, meta: { title: '活动管理', code: 'P-36' } },
      { path: 'survey-design', name: 'P-37', component: AdminActivityAndSurvey, props: { tab: 'design' }, meta: { title: '设计满意度问卷', code: 'P-37' } },
      { path: 'survey-stats', name: 'P-38', component: AdminActivityAndSurvey, props: { tab: 'stats' }, meta: { title: '满意度问卷统计', code: 'P-38' } },
    ]
  }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes,
})

router.beforeEach((to) => {
  const store = useAppStore()
  if (to.meta.public) return true
  if (!store.session.loggedIn) return '/login'
  const needRole = to.matched.find(m => m.meta.role)?.meta.role
  if (needRole && needRole !== store.session.roleCode) {
    if (store.session.roleCode === 'admin') return '/admin/monitor'
    if (store.session.roleCode === 'nurse') return '/nurse/workbench'
    return '/patient/home'
  }
  return true
})

export default router
