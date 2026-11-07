<template>
  <div class="observability">
    <el-card shadow="hover">
      <template #header>
        <div class="card-header">
          <el-icon><DataLine /></el-icon>
          <span>ReAct 可观测指标</span>
        </div>
      </template>

      <!-- 静态指标占位 -->
      <el-row :gutter="16" v-if="metrics">
        <el-col :span="6" v-for="(m, i) in metricCards" :key="i">
          <div class="metric-card">
            <div class="metric-value">{{ m.value }}</div>
            <div class="metric-label">{{ m.label }}</div>
          </div>
        </el-col>
      </el-row>

      <el-alert v-else type="info" :closable="false" title="指标数据源未接入" description="请先建立 OTel / Prometheus 数据源或接入 Langfuse" />

      <el-divider />

      <h3 style="margin:0 0 16px">📊 建议接入的指标维度</h3>
      <el-table :data="suggestedMetrics" stripe border>
        <el-table-column prop="name" label="指标" min-width="200" />
        <el-table-column prop="desc" label="说明" min-width="300" />
        <el-table-column prop="priority" label="优先级" width="100">
          <template #default="{ row }">
            <el-tag :type="row.priority === '高' ? 'danger' : row.priority === '中' ? 'warning' : 'info'" size="small">
              {{ row.priority }}
            </el-tag>
          </template>
        </el-table-column>
      </el-table>

      <el-divider />

      <h3 style="margin:0 0 16px">🔄 运行中任务实时列表</h3>
      <el-button @click="refreshRuns" :loading="loadingRuns" style="margin-bottom:12px">刷新</el-button>
      <el-table :data="runs" stripe border>
        <el-table-column prop="runId" label="Run ID" min-width="220">
          <template #default="{ row }">
            <code>{{ row.runId }}</code>
          </template>
        </el-table-column>
        <el-table-column prop="state" label="当前状态" width="120">
          <template #default="{ row }">
            <el-tag :type="stateTag(row.state)" size="small">{{ row.state }}</el-tag>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { DataLine } from '@element-plus/icons-vue'
import { getMetrics, listRuns } from '@/api/react'

const metrics = ref(null)
const runs = ref([])
const loadingRuns = ref(false)

const metricCards = [
  { label: '当前运行数', value: '--' },
  { label: '今日完成任务', value: '--' },
  { label: 'HITL 拦截率', value: '--' },
  { label: '平均迭代轮次', value: '--' }
]

const suggestedMetrics = [
  { name: 'LLM 推理耗时 p50/p90/p95', desc: 'ReActEngine.doPlanning 每次 ChatModel.call() 的耗时分布', priority: '高' },
  { name: 'Token 消耗（prompt/completion/cost）', desc: '按 runId 维度统计，关联 FinanceGlobalExceptionHandler 成本中心', priority: '高' },
  { name: '工具执行延迟分布', desc: 'ToolExecutionPipeline.execute() 的 costMs 分布，超时占比', priority: '高' },
  { name: '熔断触发次数', desc: 'CircuitBreaker 三类触发：MaxTurnsExceeded / TaskTimeout / StuckLoop', priority: '中' },
  { name: 'HITL 申请/通过/拒绝比率', desc: 'HitlApprovalInterceptor 拦截次数 vs resume 审批结果', priority: '中' },
  { name: '任务成功率 / 迭代轮次分布', desc: 'run.finished 状态 vs run.error，每轮迭代分布直方图', priority: '中' },
  { name: '上下文窗口压缩频率', desc: 'ContextWindowManager.triggerSummary 触发次数与压缩比', priority: '低' },
  { name: 'SSE 连接建立/断开次数', desc: '前端订阅 → unsubscribe 正常关闭 vs 异常断连', priority: '低' }
]

function stateTag(state) {
  const map = { PLANNING: 'primary', ACTING: 'success', OBSERVING: 'info', SUMMARIZING: 'warning', PAUSED: 'danger', FINISHED: 'success', ERROR: 'danger' }
  return map[state] || 'info'
}

async function refreshMetrics() {
  try {
    const data = await getMetrics()
    metrics.value = data
  } catch (e) { /* 占位接口可能无 code 包装 */ }
}

async function refreshRuns() {
  loadingRuns.value = true
  try {
    runs.value = await listRuns()
  } catch (e) { /* 忽略 */ }
  loadingRuns.value = false
}

onMounted(() => {
  refreshMetrics()
  refreshRuns()
  setInterval(refreshRuns, 5000)
})
</script>

<style scoped>
.card-header { display: flex; align-items: center; gap: 8px; font-weight: 600; }
.metric-card {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  color: #fff;
  border-radius: 8px;
  padding: 20px;
  text-align: center;
}
.metric-value { font-size: 32px; font-weight: 700; }
.metric-label { font-size: 13px; opacity: 0.9; margin-top: 4px; }
</style>
