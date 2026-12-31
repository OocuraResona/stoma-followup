<template>
  <div>
    <!-- 顶部个人信息卡 -->
    <div class="h5-card" style="background:linear-gradient(135deg,#173a5e,#087b76);color:#fff;border:none;">
      <div style="font-size:17px;font-weight:700;">{{ patient.name || store.session.displayName }}</div>
      <div style="font-size:12px;opacity:0.92;margin-top:4px;">
        档案号：{{ patient.fileNo || '-' }} ｜ 住院号：{{ patient.hospitalNo || '-' }}
      </div>
      <div style="font-size:12px;opacity:0.92;margin-top:3px;">
        主管医护：{{ primaryNurseName }} ｜ 科室：重医附一院肠外科
      </div>
    </div>

    <!-- 快捷切换 Tab -->
    <van-tabs v-model:active="activeTab" shrink animated color="#087b76" style="margin-bottom:10px;">
      <van-tab title="基本与家属" name="base">
        <div class="h5-card" style="margin-top:8px;">
          <strong style="color:#173a5e;display:block;margin-bottom:8px;">患者基本信息</strong>
          <van-cell-group inset>
            <van-cell title="姓名" :value="patient.name || '-'" />
            <van-cell title="性别 / 出生日期" :value="`${patient.gender || '-'} / ${patient.birth || '-'}`" />
            <van-cell title="档案号" :value="patient.fileNo || '-'" />
            <van-cell title="住院号" :value="patient.hospitalNo || '-'" />
            <van-cell title="本人手机（脱敏）" :value="patient.phone || '-'" />
            <van-cell title="主管医护" :value="primaryNurseName" />
          </van-cell-group>
        </div>

        <div class="h5-card">
          <strong style="color:#173a5e;display:block;margin-bottom:8px;">家属应急联系人（课次 18-2）</strong>
          <van-cell-group inset>
            <van-cell title="家属姓名及关系" :value="patient.familyContact || '暂未登记'" />
            <van-cell title="家属应急电话" :value="patient.familyPhone || '暂未登记'" />
          </van-cell-group>
        </div>

        <div class="h5-card">
          <strong style="color:#173a5e;display:block;margin-bottom:8px;">快捷入口</strong>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <van-button size="small" type="primary" plain @click="router.push('/patient/survey')">满意度问卷 (P-09)</van-button>
            <van-button size="small" type="success" plain @click="router.push('/patient/report')">康复报告 (P-10)</van-button>
            <van-button size="small" type="warning" plain @click="router.push('/patient/tickets')">人工咨询 (P-07)</van-button>
          </div>
        </div>
      </van-tab>

      <van-tab title="手术信息" name="surgery">
        <div style="margin-top:8px;">
          <van-empty v-if="surgeries.length === 0" description="暂无手术登记记录" image-size="56" />
          <div v-for="s in surgeries" :key="s.id" class="h5-card">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px;">
              <b style="color:#173a5e;">{{ s.diagnosis }}</b>
              <van-tag type="primary">{{ s.stomaType }}</van-tag>
            </div>
            <van-cell-group inset>
              <van-cell title="手术日期" :value="s.opDate" />
              <van-cell title="出院日期 (D0)" :value="s.dischargeDate" />
            </van-cell-group>
          </div>
        </div>
      </van-tab>

      <van-tab title="随访记录" name="records">
        <div style="margin-top:8px;">
          <van-empty v-if="followupRecords.length === 0" description="暂无已执行的随访记录" image-size="56" />
          <div v-for="rec in followupRecords" :key="rec.attemptId" class="h5-card">
            <div style="display:flex;justify-content:space-between;align-items:center;">
              <b style="color:#173a5e;">{{ planOffsetLabel(rec.offsetDays) }}</b>
              <van-tag :type="rec.reached ? 'success' : 'warning'">{{ rec.reached ? '已完成' : '待重访' }}</van-tag>
            </div>
            <div style="font-size:12px;color:#5b7085;margin-top:4px;">
              方式：{{ rec.methodName }} ｜ 医护：{{ rec.staffName || primaryNurseName }} ｜ {{ formatDateTime(rec.contactedAt) }}
            </div>
            <div v-if="rec.process" style="margin-top:6px;font-size:12px;color:#3d5366;">
              <b>随访过程：</b>{{ rec.process }}
            </div>
            <div v-if="rec.outcome" style="margin-top:6px;background:#eef7f6;padding:8px 10px;border-radius:8px;font-size:12.5px;color:#0a5753;">
              <b>随访结论：</b>{{ rec.outcome }}
            </div>
            <div v-if="rec.lateReason" style="margin-top:4px;font-size:11.5px;color:#b9770e;">
              逾期补录说明：{{ rec.lateReason }}
            </div>
          </div>
        </div>
      </van-tab>

      <van-tab :title="`我的收藏 (${favArticles.length})`" name="favorites">
        <div style="margin-top:8px;">
          <van-empty v-if="favArticles.length === 0" description="还没有收藏宣教资料，去宣教页点击收藏吧" image-size="56" />
          <div v-for="art in favArticles" :key="art.id" class="h5-card">
            <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;">
              <b style="color:#173a5e;flex:1;min-width:0;line-height:1.45;">{{ art.title }}</b>
              <van-tag style="flex-shrink:0;white-space:nowrap;" plain type="primary">{{ art.topic }}</van-tag>
            </div>
            <div style="display:flex;gap:8px;margin-top:8px;">
              <van-button size="mini" type="primary" plain @click="readingArt = art">查看详情</van-button>
              <van-button size="mini" type="danger" plain @click="removeFav(art.id)">取消收藏</van-button>
            </div>
          </div>
        </div>
      </van-tab>

      <van-tab :title="`我的活动 (${myActivities.length})`" name="activities">
        <div style="margin-top:8px;">
          <van-empty v-if="myActivities.length === 0" description="您暂未报名公益活动" image-size="56" />
          <div v-for="act in myActivities" :key="act.id" class="h5-card">
            <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;">
              <b style="color:#173a5e;flex:1;min-width:0;line-height:1.45;">{{ act.title }}</b>
              <van-tag style="flex-shrink:0;white-space:nowrap;" :type="act.myAttended ? 'success' : 'primary'">{{ act.myAttended ? '已签到' : '已报名' }}</van-tag>
            </div>
            <div style="font-size:12px;color:#5b7085;margin-top:4px;">
              📍 {{ act.location }} ｜ 🕒 {{ act.startsAt }}
            </div>
            <div v-if="act.summary" style="margin-top:6px;font-size:12px;color:#0a5753;background:#eef7f6;padding:6px 8px;border-radius:6px;">
              成果：{{ act.summary }}
            </div>
          </div>
          <van-button size="small" type="primary" plain block @click="router.push('/patient/activities')">浏览全部公益活动 (P-08)</van-button>
        </div>
      </van-tab>
    </van-tabs>

    <van-popup v-model:show="showArtPopup" position="bottom" round style="padding:18px;max-height:75vh;overflow:auto;">
      <div v-if="readingArt">
        <h3 style="margin:0 0 8px;color:#173a5e;">{{ readingArt.title }}</h3>
        <div style="white-space:pre-line;line-height:1.7;font-size:13.5px;color:#1d2d3e;">{{ readingArt.body }}</div>
        <van-button type="primary" block style="margin-top:14px;" @click="readingArt = null">关闭</van-button>
      </div>
    </van-popup>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { showSuccessToast } from 'vant'
import { useAppStore } from '../../stores/appStore'
import { backendApi, syncIfConnected } from '../../api/client'
import { formatDate, formatDateTime, normalizeBackendPatient, planOffsetLabel } from '../../api/dataHelpers'

const router = useRouter()
const store = useAppStore()
const activeTab = ref('base')

const patient = reactive({
  name: store.session.displayName,
  gender: '-',
  birth: '-',
  fileNo: '-',
  hospitalNo: '-',
  phone: '-',
  familyContact: '',
  familyPhone: '',
})
const primaryNurseName = ref('未绑定')
const surgeries = ref([])
const followupRecords = ref([])
const articles = ref([])
const myActivities = ref([])
const favIds = ref([])
const readingArt = ref(null)
const showArtPopup = computed({ get: () => !!readingArt.value, set: (v) => { if (!v) readingArt.value = null } })

const favStorageKey = computed(() => `stoma_patient_favs_v1_${store.session.patientId || 'guest'}`)
const favArticles = computed(() => articles.value.filter(a => favIds.value.includes(a.id)))

function loadFavs() {
  try {
    const raw = localStorage.getItem(favStorageKey.value)
    favIds.value = raw ? JSON.parse(raw) : []
  } catch {
    favIds.value = []
  }
}

function removeFav(id) {
  favIds.value = favIds.value.filter(x => x !== id)
  try { localStorage.setItem(favStorageKey.value, JSON.stringify(favIds.value)) } catch {}
  showSuccessToast('已取消收藏')
}

async function loadData() {
  loadFavs()
  const pid = store.session.patientId
  try {
    const [archR, artR, actR] = await Promise.all([
      pid ? syncIfConnected(() => backendApi.getPatientArchive(pid)) : Promise.resolve({ synced: false }),
      syncIfConnected(() => backendApi.listArticles()),
      syncIfConnected(() => backendApi.listActivities()),
    ])
    if (archR.synced && archR.data) {
      Object.assign(patient, normalizeBackendPatient(archR.data.patient))
      primaryNurseName.value = archR.data.primaryNurseName || '未绑定'
      surgeries.value = (archR.data.surgeries || []).map(s => ({
        ...s, opDate: formatDate(s.opDate), dischargeDate: formatDate(s.dischargeDate),
      }))
      followupRecords.value = archR.data.followupRecords || []
    } else {
      const lp = store.currentPatient
      if (lp) Object.assign(patient, lp)
      const b = lp ? store.getActiveBinding(lp.id) : null
      primaryNurseName.value = b ? store.getStaffName(b.staffId) : '未绑定'
      surgeries.value = store.surgeries.filter(s => s.patientId === pid).map(s => ({ ...s, opDate: s.surgeryDate }))
    }
    if (artR.synced && Array.isArray(artR.data)) {
      articles.value = artR.data.filter(a => a.state === 1)
    } else {
      articles.value = store.articles.filter(a => a.status === '已发布')
    }
    if (actR.synced && Array.isArray(actR.data)) {
      myActivities.value = actR.data
        .filter(item => item.mySigned)
        .map(item => {
          const a = item.activity || item
          return {
            id: a.id, title: a.title, location: a.location,
            startsAt: formatDateTime(a.startsAt), summary: a.summary || '',
            myAttended: Boolean(item.myAttended),
          }
        })
    } else {
      myActivities.value = store.activities.filter(a =>
        store.registrations.some(r => r.activityId === a.id && r.patientId === pid && r.status === 1)
      )
    }
  } catch {}
}

onMounted(loadData)
</script>
