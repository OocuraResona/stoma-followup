import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus, { ElMessage } from 'element-plus'
import zhCn from 'element-plus/dist/locale/zh-cn.mjs'
import 'element-plus/dist/index.css'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import Vant from 'vant'
import 'vant/lib/index.css'

import App from './App.vue'
import router from './router'
import { useAppStore } from './stores/appStore'
import { setUnauthorizedHandler } from './api/client'
import './styles/main.css'

const app = createApp(App)
const pinia = createPinia()

for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}

app.use(pinia)
app.use(router)
app.use(ElementPlus, { locale: zhCn })
app.use(Vant)

// 全局 401 自动恢复：后端重启/清库/令牌过期时，自动清理当前窗口失效会话并跳回登录页，彻底杜绝僵尸页面
let lastUnauthNoticeAt = 0
setUnauthorizedHandler((msg) => {
  const store = useAppStore(pinia)
  store.logout()
  const now = Date.now()
  if (now - lastUnauthNoticeAt > 2000) {
    lastUnauthNoticeAt = now
    ElMessage.warning(msg || '登录会话已失效，请重新登录')
  }
  if (router.currentRoute.value.path !== '/login') {
    router.replace('/login')
  }
})

app.mount('#app')
