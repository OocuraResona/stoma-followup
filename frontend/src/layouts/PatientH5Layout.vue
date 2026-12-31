<template>
  <div class="h5-stage">
    <div class="h5-stage-bar">
      <div style="display:flex;align-items:center;gap:6px;">
        <van-tag type="primary" size="medium">患者端 H5 · Vant 4</van-tag>
        <van-button size="mini" :type="store.session.largeFont ? 'success' : 'default'" @click="toggleFont">
          {{ store.session.largeFont ? '大字号 150%：开' : '大字号 150%：关' }}
        </van-button>
      </div>
      <div style="display:flex;gap:6px;">
        <van-button size="mini" type="primary" plain @click="switchTo('nurse_wang')">切医护端</van-button>
        <van-button size="mini" type="warning" plain @click="switchTo('admin')">切管理端</van-button>
        <van-button size="mini" plain @click="handleLogout">退出</van-button>
      </div>
    </div>

    <div class="h5-phone" :class="{ 'large-font': store.session.largeFont }">
      <van-nav-bar
        :title="route.meta.title || '患者随访 H5'"
        :left-text="route.path !== '/patient/home' ? '首页' : ''"
        :left-arrow="route.path !== '/patient/home'"
        @click-left="router.push('/patient/home')"
      />

      <div class="h5-body">
        <router-view />
      </div>

      <nav class="h5-tabbar">
        <button class="h5-tab-btn" :class="{ active: route.path === '/patient/home' }" @click="router.push('/patient/home')">
          <span>🏠</span><span>首页</span>
        </button>
        <button class="h5-tab-btn" :class="{ active: route.path === '/patient/followups' }" @click="router.push('/patient/followups')">
          <span>📅</span><span>随访</span>
        </button>
        <button class="h5-tab-btn" :class="{ active: route.path === '/patient/education' }" @click="router.push('/patient/education')">
          <span>📘</span><span>宣教</span>
        </button>
        <button class="h5-tab-btn" :class="{ active: ['/patient/ai-qa','/patient/tickets'].includes(route.path) }" @click="router.push('/patient/ai-qa')">
          <span>💬</span><span>问答</span>
        </button>
        <button class="h5-tab-btn" :class="{ active: ['/patient/profile','/patient/activities','/patient/survey','/patient/report'].includes(route.path) }" @click="router.push('/patient/profile')">
          <span>👤</span><span>我的</span>
        </button>
      </nav>
    </div>
  </div>
</template>

<script setup>
import { useRoute, useRouter } from 'vue-router'
import { showToast, showFailToast } from 'vant'
import { useAppStore } from '../stores/appStore'
import { performUnifiedLogin, performUnifiedLogout, homeRouteForRole } from '../api/authHelper'

const route = useRoute()
const router = useRouter()
const store = useAppStore()

function toggleFont() {
  store.setWindowSession({ largeFont: !store.session.largeFont })
  showToast(store.session.largeFont ? '已开启 150% 适老化大字号' : '已恢复标准字号')
}

async function switchTo(user) {
  const res = await performUnifiedLogin(store, user, '123456')
  if (res.ok) {
    router.push(homeRouteForRole(res.roleCode))
  } else {
    showFailToast(res.msg || '切换失败')
  }
}

async function handleLogout() {
  await performUnifiedLogout(store, router)
}
</script>
