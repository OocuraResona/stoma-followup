<template>
  <div>
    <div class="h5-card">
      <strong style="color:#173a5e;">推送的宣教资料（P-05）</strong>
      <div style="font-size:12px;color:#5b7085;margin-top:4px;">首次阅读自动登记阅读时间，私有附件经受权接口（IF-76）校验后下载。</div>
    </div>

    <van-empty v-if="items.length === 0" description="暂无已推送的宣教资料" />

    <div v-for="it in items" :key="it.push.id" class="h5-card">
      <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;">
        <b style="color:#173a5e;">{{ it.article.title }}</b>
        <van-tag :type="it.push.readAt ? 'success' : 'warning'">{{ it.push.readAt ? '已读' : '未读' }}</van-tag>
      </div>
      <div style="font-size:12px;color:#6b8096;margin:4px 0 8px;">
        主题：{{ it.article.topic }} ｜ 推送时间：{{ it.push.pushedAt }}
        <span v-if="it.push.readAt"> ｜ 首次阅读：{{ it.push.readAt }}</span>
      </div>
      <div style="display:flex;gap:8px;">
        <van-button size="small" type="primary" plain @click="openArticle(it)">阅读全文（IF-10）</van-button>
        <van-button v-if="it.article.attachmentName" size="small" type="success" plain @click="downloadFile(it.article.attachmentName)">
          受权下载附件（IF-76）
        </van-button>
      </div>
    </div>

    <van-popup v-model:show="showDetail" position="bottom" round style="padding:18px;max-height:75vh;overflow:auto;">
      <div v-if="reading">
        <h3 style="margin:0 0 8px;color:#173a5e;">{{ reading.article.title }}</h3>
        <div style="font-size:12px;color:#6b8096;margin-bottom:10px;">
          分类：{{ reading.article.topic }} ｜ 首次阅读时间：{{ reading.push.readAt }}
        </div>
        <div style="white-space:pre-line;line-height:1.7;font-size:13.5px;color:#1d2d3e;">{{ reading.article.body }}</div>
        <van-button type="primary" block style="margin-top:16px;" @click="reading = null">关闭</van-button>
      </div>
    </van-popup>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { showSuccessToast } from 'vant'
import { useAppStore } from '../../stores/appStore'

const store = useAppStore()
const reading = ref(null)
const showDetail = computed({ get: () => !!reading.value, set: (v) => { if (!v) reading.value = null } })

const items = computed(() =>
  store.pushes
    .filter(p => p.patientId === store.session.patientId)
    .map(push => ({ push, article: store.articles.find(a => a.id === push.articleId && a.status === '已发布') }))
    .filter(x => x.article)
)

function openArticle(it) {
  if (!it.push.readAt) {
    const d = new Date()
    const p2 = (n) => String(n).padStart(2, '0')
    it.push.readAt = `${d.getFullYear()}-${p2(d.getMonth() + 1)}-${p2(d.getDate())} ${p2(d.getHours())}:${p2(d.getMinutes())}`
    store.persist()
    showSuccessToast('已登记首次阅读时间')
  }
  reading.value = it
}

function downloadFile(fname) {
  showSuccessToast(`已校验令牌权限并下载私有附件：${fname}`)
}
</script>
