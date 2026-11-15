<template>
  <div class="sql-agent-page">
    <!-- 顶部配置栏 -->
    <el-card shadow="never" class="config-card">
      <div class="config-bar">
        <div class="config-item">
          <el-icon :size="20" color="var(--primary-blue)"><DataAnalysis /></el-icon>
          <span class="config-label">Text-to-SQL 助手：</span>
          <el-tag type="success" effect="light" size="small">
            <el-icon :size="14" style="margin-right:2px;"><MagicStick /></el-icon>
            SQL ReactAgent
          </el-tag>
          <el-tooltip content="智能体自动查表结构、生成SQL、校验并执行查询" placement="top">
            <el-icon class="tip-icon" :size="16" color="#909399"><QuestionFilled /></el-icon>
          </el-tooltip>
        </div>
        <div class="config-item">
          <span class="config-label">会话 Session ID：</span>
          <el-input
            v-model="sessionId"
            placeholder="为空时自动生成"
            style="width: 260px"
            size="small"
          />
          <el-tooltip content="相同的 sessionId 会延续历史上下文" placement="top">
            <el-button :icon="Refresh" size="small" circle @click="generateSessionId" />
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
        <el-icon :size="48" color="#c0c4cc"><DataAnalysis /></el-icon>
        <p>开始与 SQL 助手对话</p>
        <p class="sub-tip">示例：数据库里有哪些表？</p>
        <p class="sub-tip">示例：查询用户表前 10 条数据</p>
      </div>

      <div
        v-for="(msg, idx) in messages"
        :key="msg._id || idx"
        class="message-row"
        :class="msg.role"
      >
        <div class="message-avatar">
          <el-avatar :size="36" :style="{ background: msg.role === 'user' ? 'var(--primary-blue)' : '#67c23a' }">
            <el-icon :size="18"><User v-if="msg.role === 'user'" /><Cpu v-else /></el-icon>
          </el-avatar>
        </div>
        <div class="message-body">
          <div class="message-header">
            <span class="message-role">{{ msg.role === 'user' ? '我' : 'SQL助手' }}</span>
            <span class="message-time">{{ msg.time }}</span>
          </div>
          <div class="message-content" v-html="formatContent(msg.content)"></div>
        </div>
      </div>
    </div>

    <!-- 输入区域 -->
    <div class="input-area">
      <el-input
        v-model="inputText"
        type="textarea"
        :rows="2"
        placeholder="输入你的问题，例如：查询所有用户的数量"
        resize="none"
        @keydown.enter.exact.prevent="sendMessage"
      />
      <el-button
        type="primary"
        :icon="Promotion"
        :loading="loading"
        @click="sendMessage"
        class="send-btn"
      >
        {{ loading ? '执行中...' : '发送' }}
      </el-button>
    </div>
  </div>
</template>

<script setup>
import { ref, nextTick, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import {
  DataAnalysis, MagicStick, QuestionFilled, Refresh,
  Delete, User, Cpu, Promotion
} from '@element-plus/icons-vue'
import { textToSql } from '@/api/agent'
import MarkdownIt from 'markdown-it'

const md = new MarkdownIt({ html: false, breaks: true, linkify: true })

// crypto.randomUUID 仅在安全上下文（HTTPS / localhost）可用，HTTP 访问时需降级
function genId() {
  if (window.crypto?.randomUUID) return window.crypto.randomUUID()
  return 'id-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 10)
}

const inputText = ref('')
const sessionId = ref('')
const loading = ref(false)
const messages = ref([])
const chatContainerRef = ref(null)

function generateSessionId() {
  sessionId.value = genId()
  ElMessage.success('已生成新的 Session ID')
}

function formatContent(text) {
  if (!text) return ''
  return md.render(String(text))
}

function scrollToBottom() {
  nextTick(() => {
    if (chatContainerRef.value) {
      chatContainerRef.value.scrollTop = chatContainerRef.value.scrollHeight
    }
  })
}

function clearMessages() {
  messages.value = []
  sessionId.value = ''
}

async function sendMessage() {
  const text = inputText.value.trim()
  if (!text) return
  if (loading.value) return

  const now = new Date().toLocaleTimeString('zh-CN', { hour12: false })

  // 添加用户消息
  messages.value.push({
    _id: genId(),
    role: 'user',
    content: text,
    time: now
  })
  inputText.value = ''
  scrollToBottom()

  loading.value = true

  try {
    const res = await textToSql({
      message: text,
      sessionId: sessionId.value || undefined
    })

    // BaseResponse 结构: { code, data, message }
    const now2 = new Date().toLocaleTimeString('zh-CN', { hour12: false })
    if (res && res.code !== undefined && res.code === 0 && res.data) {
      messages.value.push({
        _id: genId(),
        role: 'assistant',
        content: res.data,
        time: now2
      })
      // 如果后端返回了 sessionId，回填
      if (res.data.sessionId && !sessionId.value) {
        sessionId.value = res.data.sessionId
      }
    } else if (res && res.data) {
      // 直接返回了数据
      messages.value.push({
        _id: genId(),
        role: 'assistant',
        content: typeof res.data === 'string' ? res.data : JSON.stringify(res.data, null, 2),
        time: now2
      })
    } else if (res && res.message) {
      messages.value.push({
        _id: genId(),
        role: 'assistant',
        content: `查询失败：${res.message}`,
        time: now2
      })
    } else {
      messages.value.push({
        _id: genId(),
        role: 'assistant',
        content: '未返回有效结果',
        time: now2
      })
    }
  } catch (err) {
    const now2 = new Date().toLocaleTimeString('zh-CN', { hour12: false })
    const errMsg = err?.response?.data?.message || err?.message || '请求失败'
    messages.value.push({
      _id: genId(),
      role: 'assistant',
      content: `请求异常：${errMsg}`,
      time: now2
    })
  } finally {
    loading.value = false
    scrollToBottom()
  }
}

onMounted(() => {
  scrollToBottom()
})
</script>

<style scoped>
.sql-agent-page {
  display: flex;
  flex-direction: column;
  height: 100%;
  gap: 12px;
}

.config-card {
  flex-shrink: 0;
}

.config-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.config-item {
  display: flex;
  align-items: center;
  gap: 8px;
}

.config-label {
  font-size: 14px;
  color: #606266;
  white-space: nowrap;
}

.tip-icon {
  cursor: help;
}

.chat-container {
  flex: 1;
  overflow-y: auto;
  background: #fff;
  border-radius: 8px;
  border: 1px solid #ebeef5;
  padding: 20px;
  min-height: 300px;
}

.empty-tip {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 100%;
  color: #909399;
  gap: 8px;
}

.empty-tip .sub-tip {
  font-size: 13px;
  color: #c0c4cc;
}

.message-row {
  display: flex;
  gap: 12px;
  margin-bottom: 20px;
}

.message-row.user {
  flex-direction: row-reverse;
}

.message-avatar {
  flex-shrink: 0;
}

.message-body {
  max-width: 75%;
  display: flex;
  flex-direction: column;
}

.message-row.user .message-body {
  align-items: flex-end;
}

.message-header {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 4px;
}

.message-role {
  font-size: 13px;
  font-weight: 600;
  color: #303133;
}

.message-time {
  font-size: 12px;
  color: #c0c4cc;
}

.message-content {
  padding: 12px 16px;
  border-radius: 8px;
  font-size: 14px;
  line-height: 1.6;
  word-break: break-word;
}

.message-row.user .message-content {
  background: var(--primary-blue);
  color: #fff;
}

.message-row.assistant .message-content {
  background: #f5f7fa;
  color: #303133;
}

.message-row.assistant .message-content :deep(pre) {
  background: #1e1e1e;
  color: #d4d4d4;
  padding: 12px;
  border-radius: 6px;
  overflow-x: auto;
  margin: 8px 0;
}

.message-row.assistant .message-content :deep(code) {
  font-family: 'Courier New', monospace;
  font-size: 13px;
}

.message-row.assistant .message-content :deep(p) {
  margin: 4px 0;
}

.message-row.assistant .message-content :deep(table) {
  border-collapse: collapse;
  margin: 8px 0;
}

.message-row.assistant .message-content :deep(th),
.message-row.assistant .message-content :deep(td) {
  border: 1px solid #dcdfe6;
  padding: 6px 12px;
}

.message-row.assistant .message-content :deep(th) {
  background: #f0f2f5;
}

.input-area {
  flex-shrink: 0;
  display: flex;
  gap: 12px;
  align-items: flex-end;
}

.input-area :deep(.el-textarea__inner) {
  border-radius: 8px;
}

.send-btn {
  height: 60px;
  border-radius: 8px;
}
</style>
