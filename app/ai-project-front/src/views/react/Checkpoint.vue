<template>
  <div class="checkpoint">
    <el-card shadow="hover">
      <template #header>
        <div class="card-header">
          <el-icon><SwitchButton /></el-icon>
          <span>断点续跑</span>
        </div>
      </template>

      <el-alert type="warning" :closable="false" style="margin-bottom:16px">
        <template #title>
          <b>Checkpoint 服务已降级</b> —— ReActCheckpointService 当前为 ENABLE=false，BaseCheckpointSaver API 签名与 Spring AI 1.1.2.2 不兼容。后续升级 Graph 版本后可恢复真实快照。
        </template>
      </el-alert>

      <!-- 查询 checkpoint -->
      <el-form :inline="true" @submit.prevent="queryCheckpoint" style="margin-bottom:16px">
        <el-form-item label="Run ID">
          <el-input v-model="queryRunId" placeholder="输入运行ID查询断点快照" style="width:360px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="queryCheckpoint">查询</el-button>
        </el-form-item>
      </el-form>

      <!-- Checkpoint 列表 -->
      <div v-if="checkpoints.length > 0">
        <h4 style="margin:0 0 12px">📸 快照列表</h4>
        <el-timeline>
          <el-timeline-item
            v-for="(cp, idx) in checkpoints"
            :key="idx"
            :type="idx === 0 ? 'primary' : 'info'"
            :hollow="idx > 0"
          >
            <div class="cp-item">
              <div class="cp-header">
                <el-tag size="small" type="info">快照 #{{ checkpoints.length - idx }}</el-tag>
                <span class="cp-runid">runId: <code>{{ cp.runId }}</code></span>
                <el-tag v-if="cp.state" size="small" :type="stateTag(cp.state)">{{ cp.state }}</el-tag>
                <el-tag v-if="cp.status === 'degraded'" size="small" type="warning">降级</el-tag>
              </div>
              <p v-if="cp.note" class="cp-note">{{ cp.note }}</p>
              <pre v-if="cp.messages" class="cp-json">{{ cp.messages }}</pre>
            </div>
          </el-timeline-item>
        </el-timeline>
      </div>

      <el-empty v-else description="暂无快照记录" />

      <el-divider />

      <!-- 手动恢复区域 -->
      <h4 style="margin:0 0 12px">🔄 手动恢复</h4>
      <el-alert type="info" :closable="false" style="margin-bottom:12px">
        <template #title>
          <b>HITL 审批后的恢复</b> —— 当运行状态为 PAUSED（等待人工审批）时，可通过下方接口恢复执行。
        </template>
      </el-alert>
      <el-form :inline="true" @submit.prevent="manualResume">
        <el-form-item label="Run ID">
          <el-input v-model="resumeRunId" placeholder="PAUSED 状态的 runId" />
        </el-form-item>
        <el-form-item label="审批结果">
          <el-radio-group v-model="resumeApproved">
            <el-radio :value="true">通过</el-radio>
            <el-radio :value="false">拒绝</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="manualResume">恢复执行</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { SwitchButton } from '@element-plus/icons-vue'
import { listCheckpoints, resumeHitl } from '@/api/react'
import { ElMessage } from 'element-plus'

const queryRunId = ref('')
const resumeRunId = ref('')
const resumeApproved = ref(true)
const checkpoints = ref([])

function stateTag(state) {
  const map = { PLANNING: 'primary', ACTING: 'success', OBSERVING: 'info', PAUSED: 'danger', FINISHED: 'success', ERROR: 'danger' }
  return map[state] || 'info'
}

async function queryCheckpoint() {
  if (!queryRunId.value) { ElMessage.warning('请输入 Run ID'); return }
  try {
    const data = await listCheckpoints(queryRunId.value)
    checkpoints.value = Array.isArray(data) ? data : [data]
  } catch (e) { /* 忽略 */ }
}

async function manualResume() {
  if (!resumeRunId.value) { ElMessage.warning('请输入 Run ID'); return }
  try {
    const result = await resumeHitl({ runId: resumeRunId.value, approved: resumeApproved.value })
    ElMessage.success('恢复成功: ' + (result.state || ''))
  } catch (e) {
    ElMessage.error('恢复失败: ' + (e.message || ''))
  }
}
</script>

<style scoped>
.card-header { display: flex; align-items: center; gap: 8px; font-weight: 600; }
.cp-header { display: flex; align-items: center; gap: 8px; margin-bottom: 6px; }
.cp-runid { font-size: 12px; color: #666; }
.cp-note { color: #e6a23c; font-size: 13px; margin: 4px 0; }
.cp-json { background: #1a1a2e; color: #cfd8dc; padding: 10px; border-radius: 4px; font-size: 12px; white-space: pre-wrap; max-height: 300px; overflow-y: auto; }
</style>
