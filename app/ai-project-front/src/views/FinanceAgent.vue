<template>
  <div class="finance-agent-page">
    <el-card shadow="never" class="config-card">
      <div class="config-bar">
        <div class="config-item">
          <el-icon :size="20" color="#fa8c16"><Money /></el-icon>
          <span class="config-label">金融智能体：</span>
          <el-tag type="warning" effect="light" size="small">
            <el-icon :size="14" style="margin-right: 2px;"><Cpu /></el-icon>
            金融风控 Agent（额度查询 / 规则校验 / 产品推荐）
          </el-tag>
        </div>
        <div class="config-item">
          <span class="config-label">会话 Thread ID：</span>
          <el-input
            v-model="threadId"
            placeholder="为空时自动生成 UUID"
            style="width: 280px"
            size="small"
          />
          <el-tooltip content="生成新 Thread ID" placement="top">
            <el-button :icon="Refresh" size="small" circle @click="generateThreadId" />
          </el-tooltip>
        </div>
        <el-button
          type="danger"
          plain
          :icon="Delete"
          @click="clearMessages"
          size="small"
        >
          清空对话
        </el-button>
      </div>
    </el-card>

    <div class="chat-container" ref="chatContainerRef">
      <div v-if="messages.length === 0" class="empty-tip">
        <el-icon :size="48" color="#c0c4cc"><Money /></el-icon>
        <p>开始与金融智能体对话</p>
        <p class="sub-tip">示例："查询客户张三的授信额度" / "这款产品是否符合监管要求"</p>
      </div>

      <div
        v-for="(msg, idx) in messages"
        :key="msg._id || idx"
        :class="['message-item', msg.role]"
      >
        <div class="avatar">
          <el-avatar :size="36" :style="{ background: msg.role === 'user' ? '#1e95ff' : '#fa8c16' }">
            <el-icon :size="18">
              <User v-if="msg.role === 'user'" />
              <Cpu v-else />
            </el-icon>
          </el-avatar>
        </div>
        <div class="message-content">
          <div class="message-bubble">
            <template v-if="msg.role === 'assistant'">
              <div v-if="typeof msg.content === 'string'" class="md-text">{{ msg.content }}</div>
              <div v-else class="obj-wrap">
                <!-- HITL 中断状态单独展示 -->
                <div v-if="msg.content?.hitlInterrupted" class="hitl-banner">
                  <el-icon :size="18"><Warning /></el-icon>
                  <div class="hitl-info">
                    <div class="hitl-title">人工审批介入（HITL）</div>
                    <div class="hitl-reason">{{ msg.content.hitlReason || msg.content.reason || '需要人工审批' }}</div>
                  </div>
                </div>

                <el-collapse
                  :model-value="collapseStates[msg._id] || msg.collapsedState || []"
                  @update:model-value="(v) => setCollapseState(msg._id, v)"
                >
                  <el-collapse-item name="raw">
                    <template #title>
                      <span class="obj-title">
                        <el-icon :size="14"><DataBoard /></el-icon>
                        Agent 返回原始数据
                      </span>
                    </template>
                    <pre class="obj-json">{{ formatObj(msg.content) }}</pre>
                  </el-collapse-item>
                  <el-collapse-item v-if="getToolCalls(msg.content).length > 0" name="tools">
                    <template #title>
                      <span class="obj-title">
                        <el-icon :size="14"><Tools /></el-icon>
                        工具调用明细
                        <el-tag size="small" style="margin-left: 8px" type="warning">
                          {{ getToolCalls(msg.content).length }} 次
                        </el-tag>
                      </span>
                    </template>
                    <div v-for="(tc, i) in getToolCalls(msg.content)" :key="i" class="tool-item">
                      <el-tag size="small" type="warning" effect="dark">{{ tc.toolName }}</el-tag>
                      <span class="tool-args">{{ formatObj(tc.args) }}</span>
                      <div v-if="tc.result" class="tool-result">
                        <span class="result-label">返回结果：</span>
                        <span class="result-text">{{ formatObj(tc.result) }}</span>
                      </div>
                    </div>
                  </el-collapse-item>
                  <el-collapse-item v-if="msg.content?.nextMessages?.length" name="messages">
                    <template #title>
                      <span class="obj-title">
                        <el-icon :size="14"><ChatDotRound /></el-icon>
                        消息轨迹
                        <el-tag size="small" style="margin-left: 8px" type="info">
                          {{ msg.content.nextMessages.length }} 条
                        </el-tag>
                      </span>
                    </template>
                    <div v-for="(m, i) in msg.content.nextMessages" :key="i" class="msg-item">
                      <el-tag size="small" effect="plain" type="primary" style="margin-right: 6px;">
                        {{ m.type }}
                      </el-tag>
                      <span class="msg-text">{{ extractText(m) }}</span>
                    </div>
                  </el-collapse-item>
                </el-collapse>
              </div>
              <span v-if="msg.streaming" class="typing-cursor">|</span>
            </template>
            <template v-else>
              <span class="message-text">{{ msg.content }}</span>
            </template>
          </div>
          <div class="message-meta">
            <el-tag size="small" type="info" effect="plain">{{ msg.time }}</el-tag>
          </div>
        </div>
      </div>
    </div>

    <div class="input-area">
      <el-input
        v-model="inputMessage"
        type="textarea"
        :rows="2"
        placeholder="输入问题（如：查询客户 XXX 的授信额度），按 Enter 发送，Shift+Enter 换行"
        resize="none"
        @keydown.enter.exact.prevent="sendMessage"
        :disabled="loading"
      />
      <el-button
        type="primary"
        :icon="Promotion"
        @click="sendMessage"
        :loading="loading"
        :disabled="!inputMessage.trim()"
        class="send-btn"
      >
        {{ loading ? 'Agent 思考中...' : '发送' }}
      </el-button>
    </div>

    <!-- HITL 审批弹窗 -->
    <el-dialog
      v-model="hitlDialogVisible"
      title="金融智能体：需要您的审批"
      width="520px"
      :close-on-click-modal="false"
    >
      <div class="hitl-dialog-content">
        <el-alert
          type="warning"
          show-icon
          :closable="false"
          :title="hitlState.reason || '该操作需要人工审批'"
          style="margin-bottom: 16px;"
        />
        <div class="hitl-detail">
          <div class="hitl-detail-title">待审批事项：</div>
          <pre class="hitl-detail-json">{{ formatObj(hitlState.payload || hitlState.data || hitlState) }}</pre>
        </div>
        <el-input
          v-model="hitlDescription"
          type="textarea"
          :rows="2"
          placeholder="审批备注（可选）"
        />
      </div>
      <template #footer>
        <el-button @click="hitlDialogVisible = false" :disabled="hitlLoading">取消</el-button>
        <el-button
          type="danger"
          @click="handleHitlApprove('rejected')"
          :loading="hitlLoading"
        >
          拒绝
        </el-button>
        <el-button
          type="success"
          @click="handleHitlApprove('approved')"
          :loading="hitlLoading"
        >
          通过
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, nextTick, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import {
  ChatDotRound, User, Money, Cpu, Promotion, Delete, Refresh,
  Tools, DataBoard, Warning
} from '@element-plus/icons-vue'
import { financeAgentChat, financeAgentApprove } from '@/api/finance'

const inputMessage = ref('')
const loading = ref(false)
const messages = ref([])
const threadId = ref('')
const chatContainerRef = ref(null)
const collapseStates = reactive({})

// HITL 弹窗
const hitlDialogVisible = ref(false)
const hitlLoading = ref(false)
const hitlDescription = ref('')
const hitlState = reactive({
  threadId: '',
  reason: '',
  payload: null
})

function generateThreadId() {
  const uuid = window.crypto?.randomUUID?.() ||
    ('thread-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 8))
  threadId.value = uuid
  ElMessage.success(`已生成 Thread ID：${uuid}`)
}

function nowTime() {
  const d = new Date()
  const p = (n) => String(n).padStart(2, '0')
  return `${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}

function scrollToBottom() {
  nextTick(() => {
    if (chatContainerRef.value) {
      chatContainerRef.value.scrollTop = chatContainerRef.value.scrollHeight
    }
  })
}

function formatObj(o) {
  if (o === null || o === undefined) return String(o)
  try {
    return JSON.stringify(o, null, 2)
  } catch {
    return String(o)
  }
}

function extractText(m) {
  if (!m) return ''
  if (typeof m === 'string') return m
  if (typeof m.getText === 'function') {
    try { return m.getText() } catch { /* empty */ }
  }
  if (m.text) return m.text
  if (m.content) return typeof m.content === 'string' ? m.content : formatObj(m.content)
  return formatObj(m)
}

function setCollapseState(id, value) {
  if (!id) return
  collapseStates[id] = value
}

let _msgIdCounter = 0
function nextMsgId() {
  return 'm_' + (++_msgIdCounter) + '_' + Date.now().toString(36)
}

function getToolCalls(state) {
  if (!state) return []
  const calls = []
  const list = state.toolCalls || state.tools || []
  for (const tc of list) {
    calls.push({
      toolName: tc.toolName || tc.name || 'unknown',
      args: tc.args || tc.arguments || {},
      result: tc.result || null
    })
  }
  return calls
}

function openHitlDialog(data) {
  hitlState.threadId = data?.threadId || threadId.value
  hitlState.reason = data?.hitlReason || data?.reason || '需要人工审批'
  hitlState.payload = data?.payload || data || null
  hitlDescription.value = ''
  hitlDialogVisible.value = true
}

async function handleHitlApprove(decision) {
  hitlLoading.value = true
  try {
    const res = await financeAgentApprove({
      threadId: hitlState.threadId,
      decision,
      description: hitlDescription.value
    })
    hitlDialogVisible.value = false
    ElMessage.success(decision === 'approved' ? '已通过审批，Agent 继续执行' : '已拒绝该操作')

    // 把审批回复追加为一条新的 assistant 消息
    const data = res.data !== undefined ? res.data : res
    let niceText = ''
    if (data && Array.isArray(data.nextMessages) && data.nextMessages.length > 0) {
      const last = data.nextMessages[data.nextMessages.length - 1]
      niceText = extractText(last)
    }
    messages.value.push({
      _id: nextMsgId(),
      role: 'assistant',
      content: niceText && typeof niceText === 'string' && niceText.length > 0
        ? niceText
        : (data || `审批已${decision === 'approved' ? '通过' : '拒绝'}`),
      time: nowTime(),
      streaming: false,
      collapsedState: ['raw']
    })
    scrollToBottom()
  } catch (e) {
    ElMessage.error(e?.message || '审批请求失败')
  } finally {
    hitlLoading.value = false
  }
}

async function sendMessage() {
  const text = inputMessage.value.trim()
  if (!text) return
  const tid = threadId.value || (window.crypto?.randomUUID?.() || `thread_${Date.now()}`)
  if (!threadId.value) threadId.value = tid

  messages.value.push({
    _id: nextMsgId(),
    role: 'user',
    content: text,
    time: nowTime()
  })
  inputMessage.value = ''
  scrollToBottom()

  const aiMsg = {
    _id: nextMsgId(),
    role: 'assistant',
    content: '金融智能体思考中…',
    time: nowTime(),
    streaming: true,
    collapsedState: []
  }
  messages.value.push(aiMsg)
  loading.value = true
  try {
    const res = await financeAgentChat({ userQuestion: text, threadId: tid })
    const data = res.data !== undefined ? res.data : res

    // 如果 OverAllState 里 nextMessages 最后一条有文本，优先使用该文本做友好展示
    let niceText = ''
    if (data && Array.isArray(data.nextMessages) && data.nextMessages.length > 0) {
      const last = data.nextMessages[data.nextMessages.length - 1]
      niceText = extractText(last)
    }

    aiMsg.content = niceText && typeof niceText === 'string' && niceText.length > 0
      ? niceText
      : (data || '（无内容）')

    aiMsg.collapsedState = data && Array.isArray(data.nextMessages)
      ? (data.nextMessages.length > 1 ? ['raw', 'messages'] : ['raw'])
      : ['raw']

    if (getToolCalls(data).length > 0) {
      aiMsg.collapsedState.push('tools')
    }

    // HITL 中断处理
    if (data?.hitlInterrupted) {
      ElMessage.warning('Agent 已暂停，等待人工审批')
      openHitlDialog(data)
    }
  } catch (e) {
    aiMsg.content = '请求失败：' + (e?.message || '未知错误')
    aiMsg.collapsedState = []
    ElMessage.error(e?.message || '请求失败')
  } finally {
    aiMsg.streaming = false
    loading.value = false
    scrollToBottom()
  }
}

function clearMessages() {
  messages.value = []
  ElMessage.success('已清空对话')
}

onMounted(() => {
  if (!threadId.value) generateThreadId()
})
</script>

<style scoped>
.finance-agent-page {
  height: calc(100vh - 140px);
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.config-card :deep(.el-card__body) {
  padding: 14px 20px;
}

.config-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 18px;
}

.config-item {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  color: #303133;
}

.config-label {
  font-weight: 500;
  color: #606266;
}

.chat-container {
  flex: 1;
  overflow-y: auto;
  padding: 8px 12px;
  background: #fff;
  border-radius: 10px;
  border: 1px solid #ebeef5;
}

.empty-tip {
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #909399;
  gap: 6px;
}

.sub-tip {
  font-size: 13px;
}

.message-item {
  display: flex;
  gap: 12px;
  margin-bottom: 18px;
}

.message-content {
  max-width: 82%;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.message-bubble {
  padding: 10px 14px;
  border-radius: 10px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-word;
}

.message-item.user .message-bubble {
  background: linear-gradient(135deg, #1e95ff, #00d4ff);
  color: #fff;
}

.message-item.assistant .message-bubble {
  background: linear-gradient(135deg, #fff7e6, #ffe7ba);
  color: #873800;
  border: 1px solid #ffd591;
}

.message-text,
.md-text {
  font-size: 14px;
}

.typing-cursor {
  margin-left: 2px;
  color: #fa8c16;
  animation: blink 1s infinite;
}

@keyframes blink {
  50% { opacity: 0; }
}

.obj-wrap {
  min-width: 420px;
}

.obj-title {
  display: flex;
  align-items: center;
}

.obj-json {
  background: #1e1e2e;
  color: #cdd6f4;
  padding: 12px;
  border-radius: 6px;
  font-size: 12px;
  line-height: 1.5;
  max-height: 320px;
  overflow: auto;
  margin: 0;
}

.msg-item,
.tool-item {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 8px 6px;
  border-bottom: 1px dashed #eee;
}

.tool-args {
  flex: 1;
  font-family: Menlo, Consolas, monospace;
  font-size: 12px;
  color: #505050;
  background: #fff7ed;
  padding: 6px 10px;
  border-radius: 6px;
  white-space: pre-wrap;
  word-break: break-all;
}

.tool-result {
  flex: 1;
  background: #f6ffed;
  border: 1px solid #b7eb8f;
  border-radius: 6px;
  padding: 6px 10px;
  font-size: 12px;
  margin-top: 6px;
}

.result-label {
  color: #389e0d;
  font-weight: 500;
  margin-right: 6px;
}

.result-text {
  color: #237804;
  font-family: Menlo, Consolas, monospace;
  word-break: break-all;
}

.msg-text {
  flex: 1;
  color: #303133;
  font-size: 13px;
}

.message-meta {
  display: flex;
  gap: 6px;
}

.hitl-banner {
  display: flex;
  gap: 10px;
  align-items: flex-start;
  background: #fff7e6;
  border: 1px solid #ffd591;
  border-radius: 8px;
  padding: 10px 14px;
  margin-bottom: 10px;
}

.hitl-banner .el-icon {
  color: #fa8c16;
  margin-top: 2px;
}

.hitl-info {
  flex: 1;
}

.hitl-title {
  font-size: 13px;
  font-weight: 600;
  color: #d46b08;
  margin-bottom: 2px;
}

.hitl-reason {
  font-size: 12px;
  color: #614700;
}

.hitl-dialog-content {
  padding: 4px;
}

.hitl-detail {
  margin-bottom: 14px;
}

.hitl-detail-title {
  font-size: 13px;
  font-weight: 500;
  color: #606266;
  margin-bottom: 6px;
}

.hitl-detail-json {
  background: #f5f7fa;
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 10px;
  font-size: 12px;
  line-height: 1.5;
  max-height: 180px;
  overflow: auto;
  margin: 0;
}

.input-area {
  display: flex;
  gap: 12px;
  align-items: flex-end;
}

.input-area .el-input {
  flex: 1;
}

.send-btn {
  height: 50px;
  min-width: 160px;
}
</style>
