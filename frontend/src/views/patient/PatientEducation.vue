<template>
  <div>
    <div class="h5-card">
      <strong style="color:#173a5e;">造口术后宣教知识（P-05 · 课次 17-1）</strong>
      <div style="font-size:12px;color:#5b7085;margin-top:4px;">支持查看科室已发布宣教列表与全文详情、自动回执首次阅读时间，并可一键收藏至个人中心。</div>
      <div style="margin-top:8px;display:flex;gap:6px;">
        <van-button size="mini" :type="tab === 'all' ? 'primary' : 'default'" @click="tab = 'all'">全部宣教 ({{ articles.length }})</van-button>
        <van-button size="mini" :type="tab === 'pushed' ? 'primary' : 'default'" @click="tab = 'pushed'">定向推送 ({{ pushedItems.length }})</van-button>
        <van-button size="mini" :type="tab === 'fav' ? 'warning' : 'default'" @click="tab = 'fav'">我的收藏 ({{ favIds.length }})</van-button>
      </div>
    </div>

    <van-empty v-if="displayList.length === 0" description="暂无对应宣教资料" image-size="56" />

    <div v-for="it in displayList" :key="it.key" class="h5-card">
      <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;">
        <b style="color:#173a5e;flex:1;min-width:0;line-height:1.45;">{{ it.article.title }}</b>
        <van-tag v-if="it.push" style="flex-shrink:0;white-space:nowrap;" :type="it.push.readAt ? 'success' : 'warning'">{{ it.push.readAt ? '已读' : '未读' }}</van-tag>
        <van-tag v-else style="flex-shrink:0;white-space:nowrap;" plain type="primary">{{ it.article.topic }}</van-tag>
      </div>
      <div style="font-size:12px;color:#6b8096;margin:4px 0 8px;">
        分类：{{ it.article.topic }}
        <span v-if="it.push?.pushedAt"> ｜ 推送时间：{{ it.push.pushedAt }}</span>
        <span v-if="it.push?.readAt"> ｜ 首次阅读：{{ it.push.readAt }}</span>
      </div>
      <div style="display:flex;gap:8px;">
        <van-button size="small" type="primary" plain @click="openArticle(it)">阅读全文</van-button>
        <van-button size="small" :type="isFav(it.article.id) ? 'warning' : 'default'" plain @click="toggleFav(it.article)">
          {{ isFav(it.article.id) ? '★ 已收藏' : '☆ 收藏' }}
        </van-button>
      </div>
    </div>

    <van-popup v-model:show="showDetail" position="bottom" round style="padding:18px;max-height:78vh;overflow:auto;">
      <div v-if="reading">
        <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;margin-bottom:8px;">
          <h3 style="margin:0;color:#173a5e;font-size:16px;">{{ reading.article.title }}</h3>
          <van-button size="mini" :type="isFav(reading.article.id) ? 'warning' : 'default'" plain @click="toggleFav(reading.article)">
            {{ isFav(reading.article.id) ? '★ 已收藏' : '☆ 收藏' }}
          </van-button>
        </div>
        <div style="font-size:12px;color:#6b8096;margin-bottom:10px;">
          分类：{{ reading.article.topic }}
          <span v-if="reading.push?.readAt"> ｜ 阅读时间：{{ reading.push.readAt }}</span>
        </div>
        <div style="white-space:pre-line;line-height:1.75;font-size:13.5px;color:#1d2d3e;">{{ reading.article.body }}</div>
        <van-button type="primary" block style="margin-top:16px;" @click="reading = null">关闭</van-button>
      </div>
    </van-popup>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { showSuccessToast } from 'vant'
import { useAppStore } from '../../stores/appStore'
import { backendApi, syncIfConnected } from '../../api/client'
import { formatDateTime } from '../../api/dataHelpers'

const store = useAppStore()
const tab = ref('all')
const articles = ref([])
const pushes = ref([])
const reading = ref(null)
const showDetail = computed({ get: () => !!reading.value, set: (v) => { if (!v) reading.value = null } })

const favStorageKey = computed(() => `stoma_patient_favs_v1_${store.session.patientId || 'guest'}`)
const favIds = ref([])

function loadFavs() {
  try {
    const raw = localStorage.getItem(favStorageKey.value)
    favIds.value = raw ? JSON.parse(raw) : []
  } catch {
    favIds.value = []
  }
}

function isFav(articleId) {
  return favIds.value.includes(articleId)
}

function toggleFav(article) {
  if (isFav(article.id)) {
    favIds.value = favIds.value.filter(id => id !== article.id)
    showSuccessToast('已取消收藏')
  } else {
    favIds.value = [...favIds.value, article.id]
    showSuccessToast('已收藏至个人中心「我的收藏」')
  }
  try { localStorage.setItem(favStorageKey.value, JSON.stringify(favIds.value)) } catch {}
}

const pushedItems = computed(() =>
  pushes.value
    .map(push => ({ key: `p-${push.id}`, push, article: articles.value.find(a => a.id === push.articleId) }))
    .filter(x => x.article)
)

const displayList = computed(() => {
  if (tab.value === 'pushed') return pushedItems.value
  const allWrapped = articles.value.map(article => {
    const push = pushes.value.find(p => p.articleId === article.id) || null
    return { key: `a-${article.id}`, push, article }
  })
  if (tab.value === 'fav') return allWrapped.filter(x => isFav(x.article.id))
  return allWrapped
})

async function loadData() {
  loadFavs()
  try {
    const [artR, pushR] = await Promise.all([
      syncIfConnected(() => backendApi.listArticles()),
      syncIfConnected(() => backendApi.listPushes()),
    ])
    if (artR.synced && Array.isArray(artR.data)) {
      articles.value = artR.data.filter(a => a.state === 1)
    } else {
      articles.value = store.articles.filter(a => a.status === '已发布')
    }
    if (pushR.synced && Array.isArray(pushR.data)) {
      pushes.value = pushR.data.map(p => ({
        id: p.id, articleId: p.articleId, patientId: p.patientId,
        pushedAt: formatDateTime(p.createdAt), readAt: formatDateTime(p.readAt),
      }))
    } else {
      pushes.value = store.pushes.filter(p => p.patientId === store.session.patientId)
    }
  } catch {
    articles.value = store.articles.filter(a => a.status === '已发布')
    pushes.value = store.pushes.filter(p => p.patientId === store.session.patientId)
  }
}

onMounted(loadData)

async function openArticle(it) {
  if (it.push && !it.push.readAt) {
    try {
      const r = await syncIfConnected(() => backendApi.markPushRead(it.push.id))
      if (r.synced && r.data) {
        it.push.readAt = formatDateTime(r.data.readAt) || formatDateTime(new Date().toISOString())
        showSuccessToast('已登记首次阅读时间')
      } else {
        it.push.readAt = formatDateTime(new Date().toISOString())
        store.persist()
        showSuccessToast('已登记首次阅读时间')
      }
    } catch {}
  }
  reading.value = it
}
</script>
