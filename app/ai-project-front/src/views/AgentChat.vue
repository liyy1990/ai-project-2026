<template>
  <div class="agent-chat-page">
    <el-card shadow="never" class="config-card">
      <div class="config-bar">
        <div class="config-item">
          <el-icon :size="20" color="var(--primary-blue)"><Cpu /></el-icon>
          <span class="config-label">工具智能体：</span>
          <el-tag type="success" effect="light" size="small">
            <el-icon :size="14" style="margin-right:2px;"><MagicStick /></el-icon>
            ReAct Agent (get_weather)
          </el-tag>
          <el-tooltip content="当前智能体集成了天气查询工具，可查询指定城市的天气" placement="top">
            <el-icon class="tip-icon" :size="16" color="#909399"><QuestionFilled /></el-icon>
          </el-tooltip>
        </div>
        <div class="config-item">
          <span class="config-label">会话 Thread ID：</span>
          <el-input
            v-model="threadId"
            placeholder="为空时自动生成"
            style="width: 260px"
            size="small"
          />
          <el-tooltip content="相同的 threadId 会延续历史上下文" placement="top">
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

    <!-- 对话区域 -->
    <div class="chat-container" ref="chatContainerRef">
      <div v-if="messages.length === 0" class="empty-tip">
        <el-icon :size="48" color="#c0c4cc"><ChatDotRound /></el-icon>
        <p>开始与 Agent 对话</p>
        <p class="sub-tip">示例：上海今天的天气怎么样？</p>
      </div>

      <div
        v-for="(msg, idx) in messages"
        :key="msg._id || idx"
        :class="['message-item', msg.role]"
      >
        <div class="avatar">
          <el-avatar :size="36" :style="{ background: msg.role === 'user' ? '#1e95ff' : '#722ed1' }">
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
                  <el-collapse-item v-if="msg.content?.nextMessages" name="messages">
                    <template #title>
                      <span class="obj-title">
                        <el-icon :size="14"><ChatDotRound /></el-icon>
                        消息摘要（nextMessages）
                        <el-tag size="small" style="margin-left:8px" type="info">
                          {{ msg.content.nextMessages.length }} 条
                        </el-tag>
                      </span>
                    </template>
                    <div v-for="(m, i) in msg.content.nextMessages" :key="i" class="msg-item">
                      <el-tag size="small" effect="plain" type="primary" style="margin-right:6px;">
                        {{ m.type }}
                      </el-tag>
                      <span class="msg-text">{{ extractText(m) }}</span>
                    </div>
                  </el-collapse-item>
                  <el-collapse-item v-if="getToolCalls(msg.content).length > 0" name="tools">
                    <template #title>
                      <span class="obj-title">
                        <el-icon :size="14"><Tools /></el-icon>
                        工具调用
                        <el-tag size="small" style="margin-left:8px" type="warning">
                          {{ getToolCalls(msg.content).length }} 次
                        </el-tag>
                      </span>
                    </template>
                    <div v-for="(tc, i) in getToolCalls(msg.content)" :key="i" class="tool-item">
                      <el-tag size="small" type="warning" effect="dark">{{ tc.toolName }}</el-tag>
                      <span class="tool-args">{{ formatObj(tc.args) }}</span>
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

    <!-- 输入区域 -->
    <div class="input-area">
      <el-input
        v-model="inputMessage"
        type="textarea"
        :rows="2"
        placeholder="输入问题（如：北京今天几度？），按 Enter 发送，Shift+Enter 换行"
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
        {{ loading ? '思考中...' : '发送' }}
      </el-button>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, nextTick, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import {
  ChatDotRound, User, Cpu, Promotion, Delete, Refresh,
  QuestionFilled, Tools, DataBoard
} from '@element-plus/icons-vue'
import { agentChat } from '@/api/agent'

const inputMessage = ref('')
const loading = ref(false)
const messages = ref([])
const threadId = ref('')
const chatContainerRef = ref(null)
// 用于存储每个消息的折叠状态，key 为消息唯一标识
const collapseStates = reactive({})

function generateThreadId() {
  threadId.value = 'thread-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 6)
  ElMessage.success(`已生成新 Thread ID：${threadId.value}`)
}

function nowTime() {
  const d = new Date()
  const p = n => String(n).padStart(2, '0')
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
  const list = state.toolCalls || []
  for (const tc of list) {
    calls.push({
      toolName: tc.toolName || tc.name || 'unknown',
      args: tc.args || tc.arguments || {}
    })
  }
  return calls
}

async function sendMessage() {
  const text = inputMessage.value.trim()
  if (!text) return
  const tid = threadId.value || `sess_${Date.now()}`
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
    content: '思考中…',
    time: nowTime(),
    streaming: true,
    collapsedState: []
  }
  messages.value.push(aiMsg)
  loading.value = true
  try {
    const res = await agentChat({ userQuestion: text, threadId: tid })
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
.agent-chat-page {
  height: calc(100vh - 140px);
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.config-card :deep(.el-card__body) { padding: 14px 20px; }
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
.config-label { font-weight: 500; color: #606266; }
.tip-icon { cursor: pointer; }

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
.sub-tip { font-size: 13px; }

.message-item {
  display: flex;
  gap: 12px;
  margin-bottom: 18px;
}
.message-item.user { flex-direction: row; }
.message-item.assistant { flex-direction: row; }

.message-item.user .message-content { align-items: flex-start; }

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
  background: #e6f4ff;
  color: #0d294d;
  border: 1px solid #bcd9ff;
}
.message-item.assistant .message-bubble {
  background: #f9f0ff;
  color: #2e1065;
  border: 1px solid #e9d5ff;
}
.message-text { font-size: 14px; }
.md-text { font-size: 14px; }
.typing-cursor { margin-left: 2px; color: #722ed1; animation: blink 1s infinite; }
@keyframes blink { 50% { opacity: 0; } }

.obj-wrap { min-width: 420px; }
.obj-title { display: flex; align-items: center; }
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
.msg-item, .tool-item {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 8px 6px;
  border-bottom: 1px dashed #eee;
}
.msg-text { flex: 1; color: #303133; }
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

.message-meta { display: flex; gap: 6px; }

.input-area {
  display: flex;
  gap: 12px;
  align-items: flex-end;
}
.input-area .el-input { flex: 1; }
.send-btn { height: 50px; min-width: 110px; }
</style>
