<template>
  <div class="h5-stage">
    <div class="h5-stage-bar">
      <van-tag type="success" size="medium">P-02 · 患者首次扫码绑定（Vant 4）</van-tag>
      <van-button size="mini" plain @click="router.push('/login')">返回 P-01 登录</van-button>
    </div>

    <div class="h5-phone">
      <van-nav-bar title="首次扫码绑定 · P-02" left-text="登录" left-arrow @click-left="router.push('/login')" />
      <div class="h5-body">
        <div class="h5-card">
          <div style="font-weight:700;color:#173a5e;margin-bottom:6px;">第一步：输入/扫描医护出示的 24h 绑定码</div>
          <p style="font-size:12px;color:#5b7085;margin:0 0 10px;">
            演示有效码：<span class="mono-code">STOMA2026</span>（患者周芳 / 13983116677）<br />
            演示过期码：<span class="mono-code">EXPIRED99</span>（测试失效拦截）
          </p>
          <van-field v-model="code" label="绑定码" placeholder="请输入或扫描绑定码" clearable />
          <div style="margin-top:10px;display:flex;gap:8px;">
            <van-button type="primary" block size="small" @click="doPreview">核对脱敏档案（IF-04）</van-button>
            <van-button plain type="warning" size="small" @click="testExpired">测过期码</van-button>
          </div>
        </div>

        <div v-if="preview" class="h5-card" style="border-color:#087b76;">
          <van-tag type="success" style="margin-bottom:8px;">绑定码有效 · 请核验身份并激活账号</van-tag>
          <van-cell-group inset>
            <van-cell title="档案号" :value="preview.fileNo" />
            <van-cell title="脱敏姓名" :value="preview.maskedName" />
            <van-cell title="脱敏手机号" :value="preview.maskedPhone" />
            <van-cell title="主管医护" :value="preview.staffName" />
            <van-cell title="码有效期" :value="preview.expiresAt" />
          </van-cell-group>

          <div style="font-weight:700;color:#173a5e;margin:14px 0 6px;">第二步：核验身份、完善家属信息并设置登录密码</div>
          <van-field v-model="form.name" label="真实姓名" placeholder="如：周芳" />
          <van-field v-model="form.phone" label="完整手机" placeholder="如：13983116677" />
          <van-field v-model="form.familyContact" label="家属/关系" placeholder="如：陈建国（配偶）" />
          <van-field v-model="form.familyPhone" label="家属电话" placeholder="紧急联系人手机号" />
          <van-field v-model="form.password" type="password" label="设置密码" placeholder="至少 6 位登录密码" />

          <div style="margin-top:12px;display:flex;gap:8px;">
            <van-button size="small" plain @click="fillDemo">填充周芳演示信息</van-button>
            <van-button type="success" block size="small" @click="doConfirm">确认绑定并激活登录（IF-05）</van-button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { showSuccessToast, showFailToast } from 'vant'
import { useAppStore } from '../stores/appStore'
import { backendApi, setSavedToken } from '../api/client'

const router = useRouter()
const store = useAppStore()
const code = ref('STOMA2026')
const preview = ref(null)
const form = reactive({ name: '', phone: '', familyContact: '', familyPhone: '', password: '' })
const isLocalMode = () => ['localhost', '127.0.0.1'].includes(window.location.hostname) || Boolean(import.meta.env.VITE_API_BASE)

async function doPreview() {
  if (isLocalMode()) {
    try {
      const data = await backendApi.verifyBindCode(code.value.trim())
      preview.value = {
        code: data.code || code.value.trim().toUpperCase(),
        fileNo: data.fileNo,
        maskedName: data.maskedName || '患者*',
        maskedPhone: data.maskedPhone || '139****6677',
        staffName: data.staffName,
        expiresAt: String(data.expiresAt || '').replace('T', ' ').slice(0, 16),
      }
      showSuccessToast('已从后端读取脱敏档案')
      return
    } catch (e) {
      if (e.message && !e.message.includes('Failed to fetch')) {
        preview.value = null
        showFailToast(e.message)
        return
      }
    }
  }
  const res = store.previewBindCode(code.value)
  if (!res.ok) {
    preview.value = null
    showFailToast(res.msg)
    return
  }
  preview.value = res.data
  showSuccessToast('已读取脱敏档案')
}

function testExpired() {
  code.value = 'EXPIRED99'
  doPreview()
}

function fillDemo() {
  form.name = '周芳'
  form.phone = '13983116677'
  form.familyContact = '陈建国（配偶）'
  form.familyPhone = '13983116688'
  form.password = '123456'
}

async function doConfirm() {
  if (isLocalMode()) {
    try {
      const phone = form.phone.trim()
      const data = await backendApi.activatePatient({
        code: code.value.trim(),
        patientName: form.name.trim(),
        phoneLast4: phone.slice(-4),
        username: phone,
        password: form.password,
        familyContact: form.familyContact.trim(),
        familyPhone: form.familyPhone.trim(),
      })
      setSavedToken(data.token)
      store.session = {
        loggedIn: true, userId: data.userId, username: phone, roleCode: 'patient',
        roleName: '造口术后患者', displayName: form.name.trim(), staffId: null, patientId: data.patientId, largeFont: false
      }
      store.persist()
      showSuccessToast(`账号 ${phone} 已落库激活并登录！`)
      router.push('/patient/home')
      return
    } catch (e) {
      if (e.message && !e.message.includes('Failed to fetch')) {
        showFailToast(e.message)
        return
      }
    }
  }
  const res = store.confirmScanBind({ code: code.value, ...form })
  if (!res.ok) {
    showFailToast(res.msg)
    return
  }
  showSuccessToast(`账号 ${res.username} 已自动开通并绑定！`)
  router.push('/patient/home')
}
</script>
