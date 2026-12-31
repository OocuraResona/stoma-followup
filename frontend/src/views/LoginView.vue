<template>
  <div class="login-wrap">
    <div class="login-card">
      <div class="login-left">
        <div class="badge">重庆医科大学附属第一医院 · 肠外科</div>
        <h1>造口术后随访管理系统</h1>
        <p class="lead">
          面向造口术后患者的全周期随访、临床量表评估与医患智能沟通平台
        </p>
        <div class="feature-list">
          <div>✓ <b>患者端 H5</b>（随访提醒 / 居家宣教 / AI 咨询 / 适老化大字号）</div>
          <div>✓ <b>医护端 Web</b>（患者建档 / 手术排期 / 电话随访 / 康复报告）</div>
          <div>✓ <b>管理端 Web</b>（科室组织 / 量表与问卷维护 / 知识库与工单治理）</div>
          <div>✓ <b>安全合规</b>（BCrypt 加密 / AES-GCM 隐私脱敏 / 急症红线预警）</div>
        </div>
        <div class="foot-note">重医附一院肠外科造口术后随访系统</div>
      </div>

      <div class="login-right">
        <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;margin-bottom:6px;">
          <h2 style="margin:0;color:#153654;">账号登录</h2>
          <el-tag size="small" :type="backendOnline ? 'success' : 'info'" effect="light">
            {{ backendOnline ? '服务在线' : '离线模式' }}
          </el-tag>
        </div>
        <p style="margin:0 0 18px;font-size:12.5px;color:#5b7085;">支持管理员、随访医护与已激活患者账号登录；连续失败 5 次自动锁定 15 分钟</p>

        <el-form :model="form" label-position="top" @submit.prevent="onLogin">
          <el-form-item label="登录账号 / 手机号">
            <el-input v-model="form.username" placeholder="请输入账号或手机号" size="large" clearable />
          </el-form-item>
          <el-form-item label="登录密码">
            <el-input v-model="form.password" type="password" show-password placeholder="请输入密码" size="large" @keyup.enter="onLogin" />
          </el-form-item>
          <el-button type="primary" size="large" style="width:100%;margin-top:4px;" @click="onLogin">
            登录系统
          </el-button>
        </el-form>

        <div class="qr-box" style="margin-top:22px;">
          <div>
            <strong style="color:#087b76;">首次出院患者注册？</strong>
            <div style="font-size:12px;color:#566b80;margin-top:2px;">凭医护出示的二维码绑定码核验身份、完善家属信息并设置密码</div>
          </div>
          <el-button type="success" size="small" @click="router.push('/scan-bind')">患者扫码注册</el-button>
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
import { backendApi, isLocalBackendEnv } from '../api/client'
import { performUnifiedLogin, homeRouteForRole } from '../api/authHelper'

const router = useRouter()
const store = useAppStore()
const form = reactive({ username: '', password: '' })
const backendOnline = ref(false)

onMounted(async () => {
  if (!isLocalBackendEnv()) return
  try {
    await backendApi.health()
    backendOnline.value = true
  } catch {
    backendOnline.value = false
  }
})

async function onLogin() {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入账号和密码')
    return
  }
  const res = await performUnifiedLogin(store, form.username, form.password)
  if (!res.ok) {
    ElMessage.error(res.msg)
    return
  }
  ElMessage.success(`欢迎回来，${res.displayName}`)
  router.push(homeRouteForRole(res.roleCode))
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
