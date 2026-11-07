<template>
  <div class="loan-panel">
    <el-row :gutter="16">
      <!-- 左侧：申请表单 -->
      <el-col :span="8">
        <el-card shadow="hover" class="panel-card">
          <template #header>
            <div class="card-header">
              <el-icon><EditPen /></el-icon>
              <span>借款申请</span>
            </div>
          </template>
          <el-form :model="form" label-width="100px" label-position="top">
            <el-form-item label="申请人姓名">
              <el-input v-model="form.name" placeholder="请输入姓名" @focus="handleFocus('name')" @blur="handleBlur('name')" />
            </el-form-item>
            <el-form-item label="身份证号">
              <el-input v-model="form.idCard" placeholder="18位身份证号" @focus="handleFocus('idCard')" @blur="handleBlur('idCard')" />
            </el-form-item>
            <el-form-item label="手机号">
              <el-input v-model="form.mobile" placeholder="11位手机号" @focus="handleFocus('mobile')" @blur="handleBlur('mobile')" />
            </el-form-item>
            <el-form-item label="申请金额（元）">
              <el-input-number v-model="form.requestedAmount" :min="10000" :max="10000000" :step="10000" style="width:100%" />
            </el-form-item>
            <el-form-item label="借款期限（月）">
              <el-input-number v-model="form.termMonths" :min="1" :max="36" style="width:100%" />
            </el-form-item>
            <el-form-item label="申请主体">
              <el-radio-group v-model="form.applicantType">
                <el-radio value="个人">个人</el-radio>
                <el-radio value="企业">企业</el-radio>
              </el-radio-group>
            </el-form-item>
            <el-form-item v-if="form.applicantType === '企业'" label="营业执照号">
              <el-input v-model="form.licenseNo" placeholder="统一社会信用代码" />
            </el-form-item>
            <el-button type="primary" :loading="running" :disabled="running" @click="startApproval" style="width:100%">
              {{ running ? '审批中...' : '启动智能审批' }}
            </el-button>
            <el-button v-if="runId" :disabled="!running" @click="stopStream" style="width:100%;margin-top:8px">
              停止
            </el-button>
          </el-form>
        </el-card>

        <!-- HITL 审批卡片 -->
        <el-card v-if="hitlRequest" shadow="hover" class="panel-card hitl-card">
          <template #header>
            <div class="card-header hitl-header">
              <el-icon><Warning /></el-icon>
              <span>人工审批拦截</span>
            </div>
          </template>
          <div class="hitl-content">
            <p><b>拦截原因：</b>{{ hitlRequest.reason }}</p>
            <p><b>拦截类型：</b>{{ hitlRequest.level }}</p>
            <p><b>工具：</b>{{ hitlRequest.tool }}</p>
            <p v-if="hitlRequest.params"><b>参数：</b><code>{{ JSON.stringify(hitlRequest.params) }}</code></p>
          </div>
          <div style="display:flex;gap:8px;margin-top:12px">
            <el-button type="success" @click="approveHitl(true)">审批通过</el-button>
            <el-button type="danger" @click="approveHitl(false)">审批拒绝</el-button>
          </div>
        </el-card>
      </el-col>

      <!-- 右侧：SSE 事件流 -->
      <el-col :span="16">
        <el-card shadow="hover" class="panel-card">
          <template #header>
            <div class="card-header">
              <el-icon><Connection /></el-icon>
              <span>ReAct 事件流</span>
              <el-tag v-if="runId" class="run-id-tag" size="small" type="info">runId: {{ runId.slice(0, 16) }}...</el-tag>
              <el-tag v-if="currentState" class="state-tag" :type="stateTagType" size="small">{{ currentState }}</el-tag>
            </div>
          </template>
          <div ref="eventLogRef" class="event-log">
            <div v-for="(evt, idx) in events" :key="idx" class="event-item" :class="evt.type">
              <span class="event-time">{{ evt.timestamp }}</span>
              <el-tag :type="eventTagType(evt.type)" size="small" effect="dark">{{ evt.type }}</el-tag>
              <span v-if="evt.state" class="event-state">[{{ evt.state }}]</span>
              <span v-if="evt.iteration != null" class="event-iter">iter={{ evt.iteration }}</span>
              <pre v-if="evt.payload && Object.keys(evt.payload).length > 0" class="event-payload">{{ JSON.stringify(evt.payload, null, 2) }}</pre>
            </div>
            <div v-if="events.length === 0" class="event-empty">
              点击"启动智能审批"开始 ReAct 五态循环...
            </div>
          </div>

          <!-- 最终审批结果 -->
          <div v-if="finalAnswer" class="final-result">
            <el-divider />
            <h3 style="margin:0 0 12px">📋 审批结论</h3>
            <div class="final-content">{{ finalAnswer }}</div>
            <el-tag v-if="hitlRequest" type="warning" size="large">⚠ 需人工审批</el-tag>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, nextTick, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { EditPen, Warning, Connection } from '@element-plus/icons-vue'
import { resumeHitl } from '@/api/react'

// 表单默认值：用户不修改时直接使用这些演示数据
const DEFAULT_FORM = {
  name: '张三',
  idCard: '110101199001011234',
  mobile: '13800138000',
  requestedAmount: 500000,
  termMonths: 12,
  applicantType: '个人',
  licenseNo: ''
}

const form = ref({ ...DEFAULT_FORM })

// 光标进入输入框时清除默认值，方便用户直接输入真实信息
function handleFocus(field) {
  if (form.value[field] === DEFAULT_FORM[field]) {
    form.value[field] = ''
  }
}

// 失焦后仍为空则回填默认值，保证直接点击"启动智能审批"时使用默认值
function handleBlur(field) {
  if (!String(form.value[field] ?? '').trim()) {
    form.value[field] = DEFAULT_FORM[field]
  }
}

const running = ref(false)
const runId = ref('')
const events = ref([])
const currentState = ref('')
const finalAnswer = ref('')
const hitlRequest = ref(null)
const eventLogRef = ref(null)
let eventSource = null

const stateTagType = computed(() => {
  const map = { PLANNING: 'primary', ACTING: 'success', OBSERVING: 'info', SUMMARIZING: 'warning', PAUSED: 'danger', FINISHED: 'success', ERROR: 'danger' }
  return map[currentState.value] || 'info'
})

function eventTagType(type) {
  if (type.includes('think')) return 'primary'
  if (type.includes('tool.call.running')) return 'info'
  if (type.includes('tool.call.finished')) return 'success'
  if (type.includes('run.started')) return ''
  if (type.includes('run.finished')) return 'success'
  if (type.includes('run.paused')) return 'danger'
  if (type.includes('hitl')) return 'danger'
  if (type.includes('run.final')) return 'warning'
  return 'info'
}

function scrollToBottom() {
  nextTick(() => {
    if (eventLogRef.value) {
      eventLogRef.value.scrollTop = eventLogRef.value.scrollHeight
    }
  })
}

async function startApproval() {
  events.value = []
  finalAnswer.value = ''
  hitlRequest.value = null
  currentState.value = ''
  runId.value = ''
  running.value = true

  try {
    // 输入框被清空时回退到默认值，保证直接点击"启动智能审批"也有可提交的数据
    const payload = {
      ...form.value,
      name: String(form.value.name ?? '').trim() || DEFAULT_FORM.name,
      idCard: String(form.value.idCard ?? '').trim() || DEFAULT_FORM.idCard,
      mobile: String(form.value.mobile ?? '').trim() || DEFAULT_FORM.mobile
    }
    const resp = await fetch('/finance/v1/react/loan/start', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload)
    })
    if (!resp.ok) throw new Error('HTTP ' + resp.status)

    // 从 response 的 header 或 body 里拿 runId —— 后端是异步返回，runId 在第一个事件里
    eventSource = resp.body.getReader()
    const decoder = new TextDecoder()
    let buffer = ''

    while (true) {
      const { done, value } = await eventSource.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true })

      // 解析 SSE 格式（event: xxx\ndata: {...}\n\n）
      const parts = buffer.split('\n\n')
      buffer = parts.pop() || ''
      for (const part of parts) {
        const lines = part.split('\n')
        let eventName = ''
        let dataStr = ''
        for (const line of lines) {
          if (line.startsWith('event:')) eventName = line.slice(6).trim()
          else if (line.startsWith('data:')) dataStr += line.slice(5).trim()
        }
        if (!dataStr) continue
        try {
          const evt = JSON.parse(dataStr)
          if (!runId.value && evt.traceId) runId.value = evt.traceId
          if (evt.state) currentState.value = evt.state
          // run.final 事件里可能带 hitl
          if (evt.type === 'run.paused.hitl' && evt.payload?.hitl) {
            hitlRequest.value = evt.payload.hitl
          }
          if (evt.type === 'run.final') {
            if (evt.finalState === 'PAUSED' && evt.hitl) {
              hitlRequest.value = evt.hitl
            } else {
              finalAnswer.value = evt.answer || ''
              running.value = false
            }
          }
          events.value.push(evt)
          scrollToBottom()
        } catch (e) {
          // 非 JSON 忽略
        }
      }
    }
  } catch (err) {
    ElMessage.error('启动失败: ' + err.message)
  } finally {
    running.value = false
  }
}

function stopStream() {
  if (eventSource) {
    eventSource.cancel()
    eventSource = null
  }
  running.value = false
}

async function approveHitl(approved) {
  try {
    await resumeHitl({ runId: runId.value, approved })
    hitlRequest.value = null
    ElMessage.success(approved ? '已审批通过，继续执行' : '已审批拒绝')
    // resume 后后端 SSE 不会自动恢复（因为前端 reader 已经 close），需要重新 start 这个 run
    // 但 ReActEngine.resume + runUntilTerminal 是后端驱动的，SSE 事件会继续推
    // 前端需要重新建立连接 —— 简化处理：提示用户
    ElMessage.info('HITL 恢复请求已发送，如事件流中断请点击"启动智能审批"重新连接')
  } catch (err) {
    ElMessage.error('HITL 恢复失败: ' + err.message)
  }
}
</script>

<style scoped>
.loan-panel { display: flex; flex-direction: column; gap: 16px; }
.panel-card { margin-bottom: 16px; }
.card-header { display: flex; align-items: center; gap: 8px; font-weight: 600; }
.hitl-header { color: #e6a23c; }
.run-id-tag { margin-left: auto; font-family: monospace; }
.state-tag { margin-left: 8px; }

.event-log {
  height: 520px;
  overflow-y: auto;
  background: #1a1a2e;
  border-radius: 6px;
  padding: 12px;
  font-family: 'Menlo', 'Consolas', monospace;
  font-size: 12px;
  line-height: 1.6;
}
.event-item { padding: 4px 0; border-bottom: 1px dashed #333; }
.event-time { color: #888; margin-right: 8px; }
.event-state { color: #64b5f6; margin: 0 4px; }
.event-iter { color: #a5d6a7; }
.event-payload {
  margin: 4px 0 4px 60px;
  padding: 8px;
  background: #0f0f1a;
  border-radius: 4px;
  color: #cfd8dc;
  font-size: 11px;
  white-space: pre-wrap;
  word-break: break-all;
  max-height: 200px;
  overflow-y: auto;
}
.event-empty { color: #666; text-align: center; padding: 40px; }

.final-result { margin-top: 8px; padding: 16px; background: #f0f9eb; border-radius: 6px; }
.final-content { white-space: pre-wrap; line-height: 1.8; }
.hitl-card { border-color: #e6a23c; }
.hitl-content p { margin: 4px 0; }
.hitl-content code { background: #f5f5f5; padding: 2px 6px; border-radius: 3px; font-size: 12px; }
</style>
