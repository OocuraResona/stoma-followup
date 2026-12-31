<template>
  <div>
    <div class="h5-card" style="background:#eef7f6;border-color:#b8dcd9;">
      <div style="font-weight:700;color:#0a5753;font-size:13px;">AI 智能随访助手（P-06 · DeepSeek + 知识库）</div>
      <div style="font-size:11.5px;color:#3c5366;margin-top:4px;">
        仅依据科室已审核资料作答；输入“<b>大出血 / 晕厥 / 剧烈腹痛</b>”可测试急症硬拦截。
      </div>
      <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:8px;">
        <van-button size="mini" plain type="primary" @click="quickAsk('术后饮食要注意什么？')">问：术后饮食</van-button>
        <van-button size="mini" plain type="danger" @click="quickAsk('我刚才造口大出血且剧烈腹痛怎么办？')">测：急症词拦截</van-button>
      </div>
    </div>

    <div v-for="q in myQuestions" :key="q.id" class="h5-card">
      <div style="text-align:right;margin-bottom:8px;">
        <span style="display:inline-block;background:#1f4e79;color:#fff;padding:8px 11px;border-radius:10px 10px 2px 10px;font-size:13px;text-align:left;">
          {{ q.question }}
        </span>
      </div>

      <div v-if="q.emergency" class="emergency-banner">
        <div style="font-weight:700;margin-bottom:4px;">⚠️ 急症规则已触发（未调用大模型）</div>
        <div style="font-size:12.5px;line-height:1.55;">{{ q.answer }}</div>
        <van-button type="danger" size="small" block style="margin-top:8px;" @click="goTicket(q.question)">
          立即申请人工医护服务（转 P-07）
        </van-button>
      </div>

      <div v-else style="background:#f4f8fc;padding:10px 12px;border-radius:10px 10px 10px 2px;font-size:12.5px;line-height:1.6;white-space:pre-line;">
        {{ q.answer }}
        <div v-if="q.sources.length" style="margin-top:6px;font-size:11px;color:#087b76;">
          参考来源：{{ q.sources.join('；') }}
        </div>
      </div>
    </div>

    <div class="h5-card">
      <van-field v-model="inputText" rows="2" autosize type="textarea" placeholder="请输入居家护理、饮食或造口问题..." />
      <div style="display:flex;gap:8px;margin-top:8px;">
        <van-button type="primary" block size="small" @click="sendQuestion">发送提问（IF-11）</van-button>
        <van-button type="warning" plain size="small" style="flex-shrink:0;white-space:nowrap;padding:0 12px;" @click="router.push('/patient/tickets')">转人工</van-button>
      </div>
      <div style="font-size:11px;color:#8a9eb2;margin-top:8px;text-align:center;">
        免责声明：AI 答复仅作造口居家护理宣教参考，不构成医疗诊断；遇急症请立即就医。
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { showToast, showSuccessToast } from 'vant'
import { useAppStore } from '../../stores/appStore'
import { backendApi, syncIfConnected } from '../../api/client'

const router = useRouter()
const store = useAppStore()
const inputText = ref('')
const myQuestions = computed(() => store.questions.filter(q => q.patientId === store.session.patientId))

onMounted(async () => {
  try {
    const r = await syncIfConnected(() => backendApi.listAiQuestions())
    if (r.synced && Array.isArray(r.data)) {
      const pid = store.session.patientId || 1
      const remoteList = r.data
        .slice()
        .reverse()
        .map(q => ({
          id: q.id,
          patientId: q.patientId || pid,
          question: q.content,
          answer: q.answer,
          sources: [],
          emergency: q.mode === 3,
          createdAt: String(q.answeredAt || q.createdAt || '').replace('T', ' ').slice(0, 16),
        }))
      store.questions = [
        ...store.questions.filter(q => q.patientId !== pid),
        ...remoteList,
      ]
    }
  } catch {}
})

async function sendQuestion() {
  const txt = inputText.value.trim()
  if (!txt) {
    showToast('请输入您的问题')
    return
  }
  inputText.value = ''
  try {
    const r = await syncIfConnected(() => backendApi.askAi(txt))
    if (r.synced && r.data) {
      const d = r.data
      const sources = (d.retrievedSources || []).map(s => `《${s.title}》`)
      store.questions.push({
        id: d.questionId || Date.now(),
        patientId: store.session.patientId || 1,
        question: txt,
        answer: d.emergency && d.emergencyTicketId
          ? `${d.answer}\n\n【系统已升级处理】已自动为您生成加急人工咨询工单 #${d.emergencyTicketId}，并同步通知主管医护与科室负责人（${d.notifiedCount || 0} 人），请保持电话畅通！`
          : d.answer,
        sources,
        emergency: !!d.emergency,
        createdAt: '刚刚',
      })
      store.persist()
      if (d.emergency && d.emergencyTicketId) {
        showSuccessToast(`已自动建加急工单 #${d.emergencyTicketId} 并通知医护`)
      }
      return
    }
  } catch (e) {
    showToast(e.message || '后端暂不可达，已切至本地问答')
  }
  store.askAi(txt)
}

function quickAsk(txt) {
  inputText.value = txt
  sendQuestion()
}

function goTicket(prefill) {
  router.push({ path: '/patient/tickets', query: { prefill } })
}
</script>
