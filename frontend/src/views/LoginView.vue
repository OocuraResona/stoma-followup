<template>
  <div class="login-wrap">
    <div class="login-card">
      <div class="login-left">
        <div class="badge">重医附一院 · 肠外科单院试点</div>
        <h1>造口术后随访管理系统</h1>
        <p class="lead">
          三端统一登录入口（P-01） · 登录后按角色自动路由至对应端并动态过滤菜单
        </p>
        <div class="feature-list">
          <div>✓ <b>患者端 H5</b>（Vue 3 + Vant 4 · 150% 适老化大字号）</div>
          <div>✓ <b>医护端 Web</b>（Vue 3 + Element Plus 2.x · 随访/量表/报告）</div>
          <div>✓ <b>管理端 Web</b>（科室负责人兼信息科 · RBAC/审批/监控）</div>
          <div>✓ <b>全 38 页实时联动</b>（共享状态层 · 支持 9 步主流程全跑通）</div>
        </div>
        <div class="foot-note">24 软工 14 班 · 罗灿（249971123） · 系统设计 V1.0 可交互原型</div>
      </div>

      <div class="login-right">
        <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;margin-bottom:6px;">
          <h2 style="margin:0;color:#153654;">账号登录</h2>
          <el-tag size="small" :type="backendOnline ? 'success' : 'info'" effect="light">
            {{ backendOnline ? 'Spring Boot 后端在线' : '离线演示模式' }}
          </el-tag>
        </div>
        <p style="margin:0 0 18px;font-size:12.5px;color:#5b7085;">连续失败 5 次自动锁定 15 分钟（演示密码均为 123456）</p>

        <el-form :model="form" label-position="top" @submit.prevent="onLogin">
          <el-form-item label="登录名">
            <el-input v-model="form.username" placeholder="请输入账号或手机号" size="large" clearable />
          </el-form-item>
          <el-form-item label="密码">
            <el-input v-model="form.password" type="password" show-password placeholder="请输入密码" size="large" @keyup.enter="onLogin" />
          </el-form-item>
          <el-button type="primary" size="large" style="width:100%;margin-top:4px;" @click="onLogin">
            登录系统（IF-01）
          </el-button>
        </el-form>

        <el-divider>一键切换演示账号</el-divider>

        <div class="demo-grid">
          <el-button size="small" plain type="primary" @click="quickLogin('admin')">管理端 · admin</el-button>
          <el-button size="small" plain type="success" @click="quickLogin('nurse_wang')">医护端 · nurse_wang</el-button>
          <el-button size="small" plain type="info" @click="quickLogin('nurse_chen')">医护端 · nurse_chen</el-button>
          <el-button size="small" plain type="warning" @click="quickLogin('patient_li')">患者 H5 · patient_li</el-button>
        </div>

        <div class="qr-box">
          <div>
            <strong style="color:#087b76;">首次出院患者？</strong>
            <div style="font-size:12px;color:#566b80;margin-top:2px;">无需预建账号，扫描绑定码核验身份并激活</div>
          </div>
          <el-button type="success" size="small" @click="router.push('/scan-bind')">进入 P-02 首次扫码</el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAppStore } from '../stores/appStore'
import { backendApi, setSavedToken } from '../api/client'

const router = useRouter()
const store = useAppStore()
const form = reactive({ username: 'nurse_wang', password: '123456' })
const backendOnline = ref(false)

onMounted(async () => {
  const isLocal = ['localhost', '127.0.0.1'].includes(window.location.hostname)
  if (!isLocal && !import.meta.env.VITE_API_BASE) return
  try {
    await backendApi.health()
    backendOnline.value = true
  } catch {
    backendOnline.value = false
  }
})

function goRoleHome(roleCode) {
  if (roleCode === 'admin') router.push('/admin/monitor')
  else if (roleCode === 'nurse') router.push('/nurse/workbench')
  else router.push('/patient/home')
}

async function onLogin() {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入账号和密码')
    return
  }
  const username = form.username.trim()
  if (backendOnline.value) {
    try {
      const remote = await backendApi.login(username, form.password)
      setSavedToken(remote.token)
      const pf = remote.profile || {}
      const roleCode = pf.scope === 2 ? 'admin' : (pf.scope === 1 ? 'nurse' : 'patient')
      store.session = {
        loggedIn: true,
        userId: pf.userId,
        username: pf.username || username,
        roleCode,
        roleName: pf.roleName || '',
        displayName: pf.displayName || username,
        staffId: pf.staffId || null,
        patientId: pf.patientId || null,
        largeFont: store.session.largeFont || false,
      }
      store.persist()
      ElMessage.success(`欢迎回来，${store.session.displayName}`)
      goRoleHome(roleCode)
      return
    } catch (e) {
      ElMessage.error(e.message || '后端登录校验失败')
      return
    }
  }
  const res = store.login(username, form.password)
  if (!res.ok) {
    ElMessage.error(res.msg)
    return
  }
  ElMessage.success(`欢迎回来，${store.session.displayName}`)
  goRoleHome(res.roleCode)
}

function quickLogin(u) {
  form.username = u
  form.password = '123456'
  onLogin()
}
</script>

<style scoped>
.login-wrap {
  min-height: 100vh;
  background: linear-gradient(135deg, #163757 0%, #1f4e79 52%, #087b76 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
}
.login-card {
  width: 100%;
  max-width: 900px;
  background: #fff;
  border-radius: 16px;
  overflow: hidden;
  display: grid;
  grid-template-columns: 1.05fr 1fr;
  box-shadow: 0 24px 60px rgba(10, 30, 50, 0.32);
}
.login-left {
  background: linear-gradient(180deg, #173a5e 0%, #0e5a63 100%);
  color: #fff;
  padding: 36px 32px;
  display: flex;
  flex-direction: column;
}
.badge {
  display: inline-block;
  align-self: flex-start;
  background: rgba(255, 255, 255, 0.16);
  padding: 4px 12px;
  border-radius: 999px;
  font-size: 12px;
  margin-bottom: 16px;
}
.login-left h1 {
  margin: 0 0 10px;
  font-size: 26px;
  letter-spacing: 0.5px;
}
.lead {
  font-size: 13.5px;
  color: #cfe4f5;
  line-height: 1.6;
  margin: 0 0 24px;
}
.feature-list {
  display: flex;
  flex-direction: column;
  gap: 11px;
  font-size: 13px;
  color: #eef7fd;
  line-height: 1.5;
}
.foot-note {
  margin-top: auto;
  padding-top: 24px;
  font-size: 11.5px;
  color: #a4c6df;
}
.login-right {
  padding: 34px 32px;
}
.demo-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}
.demo-grid :deep(.el-button) {
  margin-left: 0 !important;
  width: 100%;
}
.qr-box {
  margin-top: 18px;
  background: #eef8f7;
  border: 1px solid #bde3df;
  border-radius: 10px;
  padding: 12px 14px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}
@media (max-width: 768px) {
  .login-card { grid-template-columns: 1fr; }
  .login-left { padding: 24px 20px; }
  .login-right { padding: 24px 20px; }
}
</style>
