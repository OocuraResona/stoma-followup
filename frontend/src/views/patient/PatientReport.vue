<template>
  <div>
    <div class="h5-card">
      <strong style="color:#173a5e;">我的阶段康复报告（P-10 · 仅本人可见）</strong>
      <div style="font-size:12px;color:#5b7085;margin-top:4px;">按手术与统计截止日递增版本号保留快照，趋势严格按同表同版本同维度展示。</div>
    </div>

    <van-empty v-if="myReports.length === 0" description="医护尚未生成康复分析报告" />

    <div v-for="rep in myReports" :key="rep.id" class="h5-card">
      <div style="display:flex;justify-content:space-between;align-items:center;">
        <b style="color:#173a5e;">报告版本 v{{ rep.version }}</b>
        <van-tag type="success">截止日 {{ rep.cutoff }}</van-tag>
      </div>
      <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;margin:10px 0;">
        <div style="background:#f3f7fb;border-radius:8px;padding:10px;text-align:center;">
          <div style="font-size:11.5px;color:#5b7085;">到期应访 / 已完成</div>
          <div style="font-size:20px;font-weight:700;color:#1f4e79;margin-top:2px;">{{ rep.doneCount }} / {{ rep.dueCount }}</div>
        </div>
        <div style="background:#eef7f6;border-radius:8px;padding:10px;text-align:center;">
          <div style="font-size:11.5px;color:#5b7085;">阶段随访完成率</div>
          <div style="font-size:20px;font-weight:700;color:#087b76;margin-top:2px;">
            {{ rep.dueCount > 0 ? Math.round((rep.doneCount / rep.dueCount) * 100) + '%' : '暂无到期任务' }}
          </div>
        </div>
      </div>

      <div style="font-size:12.5px;font-weight:700;color:#173a5e;margin:8px 0 6px;">分表分维度可比趋势（禁止跨表累加）</div>
      <div v-for="tr in rep.trends" :key="tr.scale + tr.dim" style="margin-bottom:8px;">
        <div style="display:flex;justify-content:space-between;font-size:12px;">
          <span>{{ tr.scale }} · <b>{{ tr.dim }}</b></span>
          <span style="color:#087b76;">{{ tr.points[tr.points.length - 1]?.score }} / {{ tr.points[tr.points.length - 1]?.max }}</span>
        </div>
        <van-progress :percentage="Math.min(100, Math.round((tr.points[tr.points.length - 1]?.score / tr.points[tr.points.length - 1]?.max) * 100))" color="#087b76" style="margin-top:4px;" />
      </div>
      <div style="font-size:11px;color:#8a9eb2;margin-top:6px;">生成时间：{{ rep.createdAt }}</div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useAppStore } from '../../stores/appStore'

const store = useAppStore()
const myReports = computed(() => store.reports.filter(r => r.patientId === store.session.patientId))
</script>
