<template>
  <div class="rollback-page" v-loading="loading" :element-loading-text="loadingText">
    <el-card shadow="never" class="header-card">
      <div class="header-bar">
        <div class="header-title">
          <el-icon :size="22" color="var(--primary-blue)"><RefreshLeft /></el-icon>
          <span class="header-label">流程回滚</span>
          <el-tag type="primary" effect="light" size="small" style="margin-left: 6px">
            Checkpoint级时间旅行
          </el-tag>
          <el-tag type="success" effect="light" size="small" style="margin-left: 4px">
            原线程零污染
          </el-tag>
        </div>
      </div>
    </el-card>

    <!-- 步骤1：输入 threadId 查询 checkpoint 历史 -->
    <el-card shadow="never" class="query-card">
      <div class="section-title"><el-icon><Search /></el-icon><span>输入会话ID查询执行历史</span></div>
      <div class="query-bar">
        <el-input
          v-model="threadIdInput"
          placeholder="输入 threadId（RECRUITMENT-xxx），粘贴完整 Redis key 也可自动识别"
          clearable
          style="width: 480px"
          @keyup.enter="handleQueryHistory"
        />
        <el-button type="primary" :icon="Search" @click="handleQueryHistory">查询历史</el-button>
      </div>

      <div v-if="cpHistory" class="status-bar">
        <el-tag type="success" effect="plain">
          快照版本：{{ cpHistory.snapshotCount }} 版
        </el-tag>
        <el-tag v-if="cpHistory.candidateName" type="info" effect="plain">
          候选人：{{ cpHistory.candidateName }}
        </el-tag>
        <el-tag v-if="cpHistory.targetPosition" type="info" effect="plain">
          岗位：{{ cpHistory.targetPosition }}
        </el-tag>
        <el-tag v-if="cpHistory.latestNode" type="warning" effect="plain">
          最新节点：{{ cpHistory.latestNode }}
        </el-tag>
        <el-tag v-if="cpHistory.latestNext && !isEndNext(cpHistory.latestNext)" type="danger" effect="plain">
          下一节点：{{ cpHistory.latestNext }}
        </el-tag>
        <el-tag v-else-if="cpHistory.latestNext" type="success" effect="dark">流程已结束</el-tag>
      </div>

      <el-alert
        v-if="cpHistory && isEndNext(cpHistory.latestNext)"
        type="warning"
        :closable="false"
        class="reject-alert"
        title="该流程已执行到终点，可从下方任意历史快照时间旅行回退到之前的节点继续执行"
      />
    </el-card>

    <!-- 步骤2：Checkpoint 级时间旅行（从历史快照恢复，不重跑前置AI节点） -->
    <el-card v-if="cpHistory && cpNodeGroups.length > 0" shadow="never" class="cp-card">
      <div class="section-title">
        <el-icon><Cpu /></el-icon><span>Checkpoint 时间旅行</span>
        <el-tag size="small" type="primary" style="margin-left: 8px" effect="light">0秒恢复·不重跑AI节点·原线程零污染</el-tag>
      </div>

      <el-alert
        type="success"
        :closable="false"
        class="cp-alert"
        title="从框架原生 checkpoint 快照中按 ID 恢复状态，fork 全新线程从该时间点继续执行，不重跑任何前置 AI 节点（解析/筛选/评分/出题/答卷都跳过），且不修改原线程历史"
      />

      <el-collapse v-model="activeCpNode" accordion style="margin-top: 12px">
        <el-collapse-item
          v-for="group in cpNodeGroups"
          :key="group.node"
          :name="group.node"
          :title="nodeGroupTitle(group)"
        >
          <el-table :data="group.snapshots" border size="small" style="width: 100%">
            <el-table-column label="版本" width="70" align="center">
              <template #default="{ row }">
                <el-tag type="info" size="small" effect="plain">#{{ row.sequenceInNode }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="checkpointId" min-width="260" show-overflow-tooltip>
              <template #default="{ row }">
                <code class="cp-code">{{ row.checkpointId || 'N/A' }}</code>
              </template>
            </el-table-column>
            <el-table-column label="下一节点" min-width="170" show-overflow-tooltip>
              <template #default="{ row }">
                <span v-if="row.next && !isEndNext(row.next)" class="next-node">{{ row.next }}</span>
                <el-tag v-else-if="isEndNext(row.next)" type="success" size="small">END</el-tag>
                <span v-else class="decision-empty">—</span>
              </template>
            </el-table-column>
            <el-table-column label="决策摘要" min-width="200" show-overflow-tooltip>
              <template #default="{ row }">
                <span class="decision-text">{{ summarizeDecision(row.state) }}</span>
                <span v-if="summarizeScore(row.state)" class="score-text"> {{ summarizeScore(row.state) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="220" align="center" fixed="right">
              <template #default="{ row }">
                <el-button
                  type="primary"
                  size="small"
                  :icon="VideoPlay"
                  :disabled="isEndNext(row.next)"
                  @click="handleReplay(row)"
                >
                  从此版时间旅行
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-collapse-item>
      </el-collapse>
    </el-card>

    <!-- 步骤3：时间旅行结果 -->
    <el-card v-if="rollbackResult" shadow="never" class="result-card">
      <div class="section-title">
        <el-icon><CircleCheck /></el-icon>
        <span>时间旅行结果</span>
      </div>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="新线程ID">
          <el-tag type="success" effect="plain">{{ rollbackResult.threadId }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="中断节点">
          <el-tag type="danger" effect="dark">{{ rollbackResult.node }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="rollbackResult.status === 'interrupted' ? 'warning' : 'info'">
            {{ rollbackResult.status }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="消息">{{ rollbackResult.message || '—' }}</el-descriptions-item>
        <el-descriptions-item label="原线程ID">
          <span style="font-family: monospace; font-size: 12px">{{ rollbackResult.originalThreadId }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="时间旅行来源节点">
          <span class="decision-text">{{ rollbackResult.forkedFromNode }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="重放执行节点数">
          <el-tag type="primary" effect="plain" size="small">
            {{ rollbackResult.replayExecutedNodes || 0 }} 个（纯内存跳过，无LLM调用）
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="重放最终节点">
          <span class="next-node">{{ rollbackResult.lastNode || '—' }}</span>
        </el-descriptions-item>
      </el-descriptions>

      <div v-if="rollbackResult.completedNodes?.length" class="completed-bar">
        <span class="completed-label">重放经过节点：</span>
        <el-tag
          v-for="(node, i) in rollbackResult.completedNodes"
          :key="node + i"
          size="small"
          effect="plain"
          type="primary"
          class="completed-tag"
        >
          {{ node }}
        </el-tag>
      </div>

      <div class="action-bar" style="margin-top: 16px">
        <el-button type="primary" :icon="Promotion" @click="emit('rollback-success', rollbackResult.threadId)">
          前往招聘流程继续操作
        </el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { ElMessage } from 'element-plus'
import {
  RefreshLeft, Search, CircleCheck, Promotion, Cpu, VideoPlay
} from '@element-plus/icons-vue'
import { getCheckpointHistory, replayFromCheckpoint } from '@/api/recruitment'

/** 时间旅行成功后通知父组件切换到招聘流程模块（携带新 threadId） */
const emit = defineEmits(['rollback-success'])

const loading = ref(false)
const loadingText = ref('正在处理，请稍候...')

const threadIdInput = ref('')
const cpHistory = ref(null)         // checkpoint 级历史
const activeCpNode = ref('')
const rollbackResult = ref(null)

/** 7 个 HITL 节点的描述映射（和后端 RecruitmentNode 一致） */
const NODE_DESC = {
  score_approval_node: '评分汇总节点-HITL确认',
  candidate_submit_node: '候选人提交笔试答案节点',
  first_interview_node: '第一轮面试节点',
  second_interview_node: '第二轮面试节点',
  hr_interview_node: 'HR面试节点',
  background_decision_node: '背景调查决策节点',
  offer_approval_node: 'offer节点-人工确认'
}

/** 按 node 对 snapshots 分组（每个节点内按原始顺序倒序） */
const cpNodeGroups = computed(() => {
  if (!cpHistory.value?.snapshots?.length) return []
  const map = new Map()
  cpHistory.value.snapshots.forEach((snap, i) => {
    if (!map.has(snap.node)) {
      map.set(snap.node, { node: snap.node, snapshots: [] })
    }
    map.get(snap.node).snapshots.push(snap)
  })
  // 按节点在流程中的顺序输出（NODE_DESC key顺序就是 NODE_ORDER）
  const groups = []
  Object.keys(NODE_DESC).forEach(node => {
    if (map.has(node)) {
      const g = map.get(node)
      g.snapshots.forEach((s, idx) => { s.sequenceInNode = idx + 1 })
      groups.push(g)
    }
  })
  // 如果有 START 等非常见节点（快照中 node=START/node=END）也附上
  map.forEach((g, node) => {
    if (!NODE_DESC[node]) {
      g.snapshots.forEach((s, idx) => { s.sequenceInNode = idx + 1 })
      groups.push(g)
    }
  })
  return groups
})

/** 查询 checkpoint 历史 */
async function handleQueryHistory() {
  if (!threadIdInput.value.trim()) {
    ElMessage.warning('请输入 threadId')
    return
  }
  loading.value = true
  loadingText.value = '正在查询 checkpoint 快照历史...'
  try {
    const res = await getCheckpointHistory(threadIdInput.value.trim())
    cpHistory.value = res?.data ?? res
    rollbackResult.value = null
    activeCpNode.value = ''

    // 自动展开最新节点所在的分组
    const groups = cpNodeGroups.value
    if (groups.length > 0) {
      const latest = cpHistory.value?.latestNode
      activeCpNode.value = (groups.find(g => g.node === latest) || groups[groups.length - 1]).node
    }

    ElMessage.success(`查询成功：共 ${cpHistory.value?.snapshotCount || 0} 版快照`)
  } catch (e) {
    ElMessage.error('查询失败：' + (e?.message || '未知错误'))
  } finally {
    loading.value = false
  }
}

/** Checkpoint 时间旅行（按快照恢复，不重跑前置AI节点，原线程零污染） */
async function handleReplay(snapshotRow) {
  if (!snapshotRow?.checkpointId) {
    ElMessage.warning('该快照无 checkpointId，无法进行时间旅行')
    return
  }
  if (isEndNext(snapshotRow.next)) {
    ElMessage.warning('该快照为流程终点，没有后续节点可重放')
    return
  }
  loading.value = true
  loadingText.value = '正在从 checkpoint 恢复执行（0秒跳转到该历史点，几乎无等待）...'
  try {
    const res = await replayFromCheckpoint({
      threadId: threadIdInput.value.trim(),
      checkPointId: snapshotRow.checkpointId
    })
    const data = res?.data ?? res
    rollbackResult.value = data
    ElMessage.success(`时间旅行成功！新线程：${data.threadId}（原线程未被修改）`)
  } catch (e) {
    ElMessage.error('时间旅行失败：' + (e?.message || '未知错误'))
  } finally {
    loading.value = false
  }
}

/** 折叠面板标题：节点名+描述+版本数量 */
function nodeGroupTitle(group) {
  const desc = NODE_DESC[group.node] || group.node
  return `${desc}（${group.node}）— 共 ${group.snapshots.length} 版快照`
}

/** 判断快照 next 是否为流程终点（兼容 END / __END__ / 空值，后端实际返回 __END__） */
function isEndNext(next) {
  if (next === null || next === undefined || String(next).trim() === '') return true
  return String(next).replace(/_/g, '').toUpperCase() === 'END'
}

/** 从 state 中提取决策字段摘要 */
function summarizeDecision(state) {
  if (!state) return ''
  const keys = [
    ['approve_result', '评分审批'],
    ['candidate_status', '笔试提交'],
    ['first_decision', '一面审批'],
    ['second_decision', '二面审批'],
    ['hr_decision', 'HR审批'],
    ['bg_decision', '背调审批'],
    ['offer_approved', 'Offer审批']
  ]
  const arr = []
  keys.forEach(([k, label]) => {
    if (state[k] !== undefined && state[k] !== null && String(state[k]).trim() !== '') {
      arr.push(`${label}:${state[k]}`)
    }
  })
  return arr.join(' ')
}

/** 从 state 中提取评分摘要 */
function summarizeScore(state) {
  if (!state) return ''
  const s = []
  if (state.score_grade) s.push(`等级=${state.score_grade}`)
  const keys = ['skill_score', 'experience_score', 'culture_score', 'parallel_scores', 'answer_score', 'answer_grade']
  keys.forEach(k => { if (state[k]) s.push(`${k}=${state[k]}`) })
  return s.slice(0, 3).join('，')
}
</script>

<style scoped>
.rollback-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-height: calc(100vh - 120px);
}
.header-card { border-radius: 8px; }
.header-bar { display: flex; justify-content: space-between; align-items: center; }
.header-title { display: flex; align-items: center; gap: 8px; }
.header-label { font-size: 18px; font-weight: 600; color: var(--el-text-color-primary); }

.query-card { border-radius: 8px; }
.query-bar { display: flex; gap: 12px; align-items: center; margin-bottom: 12px; }

.status-bar { display: flex; gap: 12px; flex-wrap: wrap; align-items: center; }
.reject-alert { margin-top: 12px; }

.cp-card { border-radius: 8px; }
.cp-alert { margin-top: 12px; }
.decision-text { font-weight: 600; color: var(--el-color-success); }
.decision-empty { color: var(--el-text-color-placeholder); }
.score-text { color: var(--el-color-primary); font-size: 12px; }
.next-node { color: var(--el-color-warning); font-family: monospace; font-size: 12px; }
.cp-code { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 12px; }

.action-bar { display: flex; gap: 12px; flex-wrap: wrap; }
.result-card { border-radius: 8px; }

.completed-bar {
  margin-top: 14px;
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}
.completed-label { font-size: 13px; color: var(--el-text-color-secondary); }
.completed-tag { font-family: monospace; }

.section-title {
  display: flex; align-items: center; gap: 6px;
  font-size: 15px; font-weight: 600; margin-bottom: 12px;
  color: var(--el-text-color-primary);
}
</style>
