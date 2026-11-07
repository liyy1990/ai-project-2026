<template>
  <div class="token-usage-page">
    <el-card shadow="never" class="section-card">
      <template #header>
        <div class="card-header">
          <span>今日实时用量</span>
          <el-button size="small" :icon="Refresh" @click="loadToday">刷新</el-button>
        </div>
      </template>
      <div class="stat-cards">
        <div class="stat-card">
          <div class="stat-value">{{ todayTotals.calls }}</div>
          <div class="stat-label">调用次数</div>
        </div>
        <div class="stat-card">
          <div class="stat-value">{{ todayTotals.prompt.toLocaleString() }}</div>
          <div class="stat-label">输入 Tokens</div>
        </div>
        <div class="stat-card">
          <div class="stat-value">{{ todayTotals.completion.toLocaleString() }}</div>
          <div class="stat-label">输出 Tokens</div>
        </div>
        <div class="stat-card cost">
          <div class="stat-value">¥{{ todayTotals.cost }}</div>
          <div class="stat-label">估算成本</div>
        </div>
      </div>
      <el-table :data="todayByModel" size="small" v-loading="todayLoading">
        <el-table-column prop="model" label="模型" min-width="120" />
        <el-table-column prop="calls" label="调用次数" width="100" align="right" />
        <el-table-column prop="prompt" label="输入 Tokens" width="130" align="right" />
        <el-table-column prop="completion" label="输出 Tokens" width="130" align="right" />
        <el-table-column prop="cost" label="成本（元）" width="120" align="right" />
      </el-table>
    </el-card>

    <el-card shadow="never" class="section-card">
      <template #header>
        <div class="card-header">
          <span>区间汇总（按场景 + 模型）</span>
          <div>
            <el-date-picker v-model="range" type="daterange" value-format="YYYY-MM-DD"
                            start-placeholder="开始日期" end-placeholder="结束日期" size="small"
                            style="width: 260px; margin-right: 8px" @change="loadSummary" />
          </div>
        </div>
      </template>
      <el-table :data="summaryRows" size="small" v-loading="summaryLoading">
        <el-table-column prop="scene" label="场景" width="140" />
        <el-table-column prop="model" label="模型" min-width="120" />
        <el-table-column prop="calls" label="调用次数" width="100" align="right" />
        <el-table-column prop="promptTokens" label="输入 Tokens" width="130" align="right" />
        <el-table-column prop="completionTokens" label="输出 Tokens" width="130" align="right" />
        <el-table-column prop="totalTokens" label="合计 Tokens" width="130" align="right" />
        <el-table-column label="成本（元）" width="120" align="right">
          <template #default="{ row }">{{ Number(row.totalCost || 0).toFixed(6) }}</template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card shadow="never" class="section-card">
      <template #header><span>调用明细</span></template>
      <el-form inline size="small">
        <el-form-item label="场景">
          <el-input v-model="filters.scene" placeholder="如 travel" clearable style="width: 140px" />
        </el-form-item>
        <el-form-item label="模型">
          <el-input v-model="filters.model" placeholder="如 qwen-max" clearable style="width: 140px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="loadRecords(1)">查询</el-button>
        </el-form-item>
      </el-form>
      <el-table :data="records" size="small" v-loading="recordsLoading">
        <el-table-column prop="createTime" label="时间" width="170" />
        <el-table-column prop="scene" label="场景" width="110" />
        <el-table-column prop="model" label="模型" min-width="110" />
        <el-table-column prop="promptTokens" label="输入" width="90" align="right" />
        <el-table-column prop="completionTokens" label="输出" width="90" align="right" />
        <el-table-column prop="totalTokens" label="合计" width="90" align="right" />
        <el-table-column label="成本（元）" width="110" align="right">
          <template #default="{ row }">{{ Number(row.cost || 0).toFixed(6) }}</template>
        </el-table-column>
        <el-table-column prop="threadId" label="threadId" min-width="160" show-overflow-tooltip />
      </el-table>
      <el-pagination class="pager" layout="total, prev, pager, next" :total="recordTotal"
                     :page-size="filters.pageSize" :current-page="filters.pageNum"
                     @current-change="loadRecords" />
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { getTodayUsage, getUsageRecords, getUsageSummary } from '@/api/token'

const todayLoading = ref(false)
const summaryLoading = ref(false)
const recordsLoading = ref(false)
const todayMap = ref({})
const summaryRows = ref([])
const records = ref([])
const recordTotal = ref(0)
const filters = ref({ pageNum: 1, pageSize: 20, scene: '', model: '' })

const day = () => new Date().toISOString().slice(0, 10)
const range = ref([day(), day()])

// 后端 today 返回平铺 Hash：{ "qwen-max:prompt": n, "qwen-max:calls": n, "qwen-max:costMicros": n }
const todayByModel = computed(() => {
  const map = {}
  for (const [key, val] of Object.entries(todayMap.value || {})) {
    const idx = key.lastIndexOf(':')
    if (idx <= 0) continue
    const model = key.slice(0, idx)
    const field = key.slice(idx + 1)
    map[model] = map[model] || { model, prompt: 0, completion: 0, calls: 0, cost: 0 }
    map[model][field] = Number(val) || 0
  }
  return Object.values(map).map(r => ({ ...r, cost: (r.cost / 1e6).toFixed(6) }))
})
const todayTotals = computed(() => todayByModel.value.reduce((acc, r) => ({
  calls: acc.calls + r.calls,
  prompt: acc.prompt + r.prompt,
  completion: acc.completion + r.completion,
  cost: (parseFloat(acc.cost) + parseFloat(r.cost)).toFixed(6)
}), { calls: 0, prompt: 0, completion: 0, cost: '0.000000' }))

async function loadToday() {
  todayLoading.value = true
  try {
    const res = await getTodayUsage()
    todayMap.value = res.data || {}
  } finally {
    todayLoading.value = false
  }
}

async function loadSummary() {
  if (!range.value?.length) return
  summaryLoading.value = true
  try {
    const res = await getUsageSummary(range.value[0], range.value[1])
    summaryRows.value = res.data || []
  } finally {
    summaryLoading.value = false
  }
}

async function loadRecords(page = filters.value.pageNum) {
  filters.value.pageNum = page
  recordsLoading.value = true
  try {
    const res = await getUsageRecords(filters.value)
    records.value = res.data?.records || []
    recordTotal.value = res.data?.total || 0
  } finally {
    recordsLoading.value = false
  }
}

onMounted(() => {
  loadToday()
  loadSummary()
  loadRecords(1)
})
</script>

<style scoped>
.token-usage-page { padding: 16px; }
.section-card { margin-bottom: 16px; }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.stat-cards { display: flex; gap: 16px; margin-bottom: 16px; }
.stat-card { flex: 1; background: #f5f7fa; border-radius: 8px; padding: 16px; text-align: center; }
.stat-card.cost { background: #ecf5ff; }
.stat-value { font-size: 24px; font-weight: 600; color: #303133; }
.stat-card.cost .stat-value { color: #409eff; }
.stat-label { margin-top: 4px; font-size: 12px; color: #909399; }
.pager { margin-top: 12px; justify-content: flex-end; }
</style>
