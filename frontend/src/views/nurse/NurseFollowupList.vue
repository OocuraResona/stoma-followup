<template>
  <div class="page-card">
    <div class="page-header-row">
      <div class="page-title-block">
        <h2>随访任务列表 <el-tag size="small">P-18 · IF-06 / IF-08</el-tag></h2>
        <p>支持按“全部、待访、到期、已访、逾期、暂停”筛选本人授权患者的随访任务</p>
      </div>
      <el-radio-group v-model="stateFilter" size="small">
        <el-radio-button v-for="s in ['全部','待访','到期','已访','逾期','暂停']" :key="s" :value="s">{{ s }}</el-radio-button>
      </el-radio-group>
    </div>

    <el-table :data="list" border stripe>
      <el-table-column label="档案号" width="115">
        <template #default="{ row }">{{ store.getPatientById(row.patientId)?.fileNo }}</template>
      </el-table-column>
      <el-table-column label="患者" width="90">
        <template #default="{ row }">{{ store.getPatientById(row.patientId)?.name }}</template>
      </el-table-column>
      <el-table-column prop="label" label="随访时点" />
      <el-table-column prop="planDate" label="原计划日" width="115" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.state === '已访' ? 'success' : row.state === '逾期' ? 'danger' : row.state === '到期' ? 'warning' : 'info'">{{ row.state }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="210">
        <template #default="{ row }">
          <el-button size="small" type="primary" link @click="router.push({ path: '/nurse/execute', query: { planId: row.id } })">
            {{ row.state === '逾期' ? '逾期补录' : '执行随访' }}(P-19)
          </el-button>
          <el-button size="small" type="success" link @click="router.push({ path: '/nurse/scales', query: { planId: row.id } })">
            填量表(P-20)
          </el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import { useAppStore } from '../../stores/appStore'

const router = useRouter()
const store = useAppStore()
const stateFilter = ref('全部')

const visibleIds = computed(() => new Set(store.visiblePatients.map(p => p.id)))
const list = computed(() =>
  store.plans.filter(p => visibleIds.value.has(p.patientId) && (stateFilter.value === '全部' || p.state === stateFilter.value))
)
</script>
