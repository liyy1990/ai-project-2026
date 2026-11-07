<template>
  <div class="finance-chat-page">
    <div class="chat-layout">
      <!-- 左侧会话列表 -->
      <div class="sidebar">
        <el-card shadow="never" class="sidebar-card">
          <div class="sidebar-header">
            <div class="sidebar-title">
              <el-icon :size="18" color="var(--primary-blue)"><ChatDotRound /></el-icon>
              <span>金融助手</span>
            </div>
            <el-tooltip content="新建会话" placement="top">
              <el-button type="primary" :icon="Plus" circle size="small" @click="createNewSession" />
            </el-tooltip>
          </div>
          <el-tag type="success" effect="light" size="small" style="margin-top: 10px;">
            <el-icon style="margin-right: 2px;"><Reading /></el-icon>
            数据源：finance_vector_store
          </el-tag>
        </el-card>

        <el-card shadow="never" class="session-list-card">
          <div class="session-list-title">会话历史</div>
          <div class="session-list">
            <div
              v-for="item in sessions"
              :key="item.conversationId"
              :class="['session-item', { active: currentConvId === item.conversationId }]"
              @click="switchSession(item)"
            >
              <el-icon :size="14" class="session-icon"><ChatDotRound /></el-icon>
              <span class="session-label">{{ item.topic }}</span>
            </div>
            <div v-if="sessions.length === 0" class="session-empty">暂无历史会话</div>
          </div>
        </el-card>
      </div>

      <!-- 右侧对话区 -->
      <div class="main-area">
        <el-card shadow="never" class="config-card">
          <div class="config-bar">
            <div class="config-item">
              <span class="config-label">当前会话：</span>
              <el-tag v-if="currentConvId" type="info" effect="plain" size="small" class="conv-tag">
                {{ currentTopic }}
              </el-tag>
              <el-tag v-else type="success" effect="light" size="small">新会话</el-tag>
              <el-button size="small" :icon="Refresh" circle @click="createNewSession" :loading="streaming" />
              <el-button size="small" type="danger" plain :icon="Delete" @click="clearMessages">
                清空
              </el-button>
            </div>
          </div>
        </el-card>

        <div class="chat-container" ref="chatContainerRef">
          <div v-if="messages.length === 0" class="empty-tip">
            <el-icon :size="48" color="#c0c4cc"><Money /></el-icon>
            <p style="font-weight: 500;">金融助手已就绪</p>
            <p class="sub-tip">试试："这款产品的年化收益率是多少？" / "助贷业务有哪些监管要求？"</p>
          </div>

          <div
            v-for="(msg, idx) in messages"
            :key="idx"
            :class="['message-item', msg.role]"
          >
            <div class="avatar">
              <el-avatar :size="36" :style="{ background: msg.role === 'user' ? '#1e95ff' : '#fa8c16' }">
                <el-icon :size="18">
                  <User v-if="msg.role === 'user'" />
                  <Money v-else />
                </el-icon>
              </el-avatar>
            </div>
            <div class="message-content">
              <div class="message-bubble">
                <template v-if="msg.role === 'assistant'">
                  <div class="markdown-body" v-html="renderMarkdown(msg.content)"></div>
                  <!-- 引用溯源 sources 卡片 -->
                  <div v-if="msg.sources && msg.sources.length > 0" class="sources-card">
                    <div class="sources-header">
                      <el-icon :size="14"><Reading /></el-icon>
                      <span>引用溯源（{{ msg.sources.length }} 条）</span>
                    </div>
                    <div class="sources-list">
                      <div v-for="(src, si) in msg.sources" :key="si" class="source-item">
                        <div class="source-file">
                          <el-icon :size="13"><Document /></el-icon>
                          <span class="source-name">{{ src.fileName || src.name || '未知文件' }}</span>
                        </div>
                        <div class="source-snippet">{{ src.snippet || src.content || src.text || '-' }}</div>
                      </div>
                    </div>
                  </div>
                </template>
                <template v-else>
                  <span class="message-text">{{ msg.content }}</span>
                </template>
                <span v-if="msg.streaming" class="typing-cursor">|</span>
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
            placeholder="输入您的金融问题，按 Enter 发送，Shift+Enter 换行"
            resize="none"
            @keydown.enter.exact.prevent="handleSend"
            :disabled="streaming"
          />
          <el-button
            type="primary"
            :icon="Promotion"
            @click="handleSend"
            :loading="streaming"
            :disabled="!inputMessage.trim()"
            class="send-btn"
          >
            {{ streaming ? '金融助手思考中...' : '发送' }}
          </el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, nextTick, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import {
  ChatDotRound, User, Money, Promotion, Refresh, Delete, Plus,
  Reading, Document
} from '@element-plus/icons-vue'
import { financeRagStream } from '@/api/finance'
import MarkdownIt from 'markdown-it'

const md = new MarkdownIt({ html: false, breaks: true, linkify: true })

/** 简易 markdown 渲染：普通文本 -> 段落，带加粗/行内 code 的基础样式 */
function renderMarkdown(content) {
  if (!content) return ''
  let html = md.render(content)
  return html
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

function generateConversationId() {
  return 'conv-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 8)
}

const inputMessage = ref('')
const streaming = ref(false)
const messages = ref([])
const chatContainerRef = ref(null)

/** 本地会话列表（仅内存，可扩展为持久化） */
const sessions = ref([])
const currentConvId = ref('')
const currentTopic = ref('新会话')

function createNewSession() {
  if (streaming.value) {
    ElMessage.warning('请等待当前回答完成')
    return
  }
  messages.value = []
  currentConvId.value = ''
  currentTopic.value = '新会话'
  ElMessage.success('已切换到新会话')
}

function switchSession(item) {
  if (streaming.value) {
    ElMessage.warning('请等待当前回答完成')
    return
  }
  currentConvId.value = item.conversationId
  currentTopic.value = item.topic
  messages.value = []
  ElMessage.info(`已切换到会话「${item.topic}」（前端 demo，历史消息需后端支持）`)
}

function clearMessages() {
  if (streaming.value) {
    ElMessage.warning('请等待当前回答完成')
    return
  }
  messages.value = []
  ElMessage.info('已清空对话')
}

/** 从 AI 回复里提取 sources（支持 JSON 里直接带 sources / 或文本里的引用格式） */
function extractSources(data) {
  if (!data) return []
  if (data.sources && Array.isArray(data.sources)) return data.sources
  if (data.data?.sources && Array.isArray(data.data.sources)) return data.data.sources
  if (Array.isArray(data)) return data
  return []
}

async function handleSend() {
  const text = inputMessage.value.trim()
  if (!text || streaming.value) return

  // 第一次发送时生成 conversationId，并把新会话加入列表
  if (!currentConvId.value) {
    currentConvId.value = generateConversationId()
    currentTopic.value = text.length > 18 ? text.slice(0, 18) + '...' : text
    sessions.value.unshift({
      conversationId: currentConvId.value,
      topic: currentTopic.value,
      time: nowTime()
    })
  }

  messages.value.push({
    role: 'user',
    content: text,
    time: nowTime(),
    streaming: false
  })
  inputMessage.value = ''
  scrollToBottom()

  const aiMsg = reactive({
    role: 'assistant',
    content: '',
    sources: [],
    time: nowTime(),
    streaming: true
  })
  messages.value.push(aiMsg)
  scrollToBottom()

  streaming.value = true

  try {
    const resp = await financeRagStream({
      message: text,
      conversationId: currentConvId.value
    })

    if (!resp.ok) {
      throw new Error(`HTTP ${resp.status}`)
    }

    const reader = resp.body.getReader()
    const decoder = new TextDecoder('utf-8')
    let buffer = ''

    while (true) {
      const { done, value } = await reader.read()
      if (done) break

      buffer += decoder.decode(value, { stream: true })

      const lines = buffer.split('\n')
      buffer = lines.pop() || ''

      for (const line of lines) {
        const trimmed = line.trim()
        if (!trimmed) continue

        if (trimmed.startsWith('data:')) {
          const chunk = trimmed.slice(5).trim()
          if (!chunk || chunk === '[DONE]') continue

          try {
            const parsed = JSON.parse(chunk)
            // 可能是纯文本，也可能是 { content, sources, ... }
            if (typeof parsed === 'string') {
              aiMsg.content += parsed
            } else if (parsed.content !== undefined) {
              aiMsg.content += parsed.content
              if (parsed.sources && Array.isArray(parsed.sources) && parsed.sources.length > 0) {
                aiMsg.sources = parsed.sources
              }
            } else {
              aiMsg.content += chunk
            }
          } catch {
            aiMsg.content += chunk
          }
        } else {
          // 非 SSE 的纯文本行
          aiMsg.content += line + '\n'
        }
        scrollToBottom()
      }
    }

    // 处理 buffer 残留
    if (buffer.trim()) {
      const trimmed = buffer.trim()
      if (trimmed.startsWith('data:')) {
        const chunk = trimmed.slice(5).trim()
        if (chunk && chunk !== '[DONE]') {
          try {
            const parsed = JSON.parse(chunk)
            if (typeof parsed === 'string') {
              aiMsg.content += parsed
            } else if (parsed.content !== undefined) {
              aiMsg.content += parsed.content
              if (parsed.sources?.length) aiMsg.sources = parsed.sources
            } else {
              aiMsg.content += chunk
            }
          } catch {
            aiMsg.content += chunk
          }
        }
      } else {
        aiMsg.content += buffer
      }
    }

    // 如果流式里没拿到 sources，尝试从 aiMsg.content 里找 JSON 片段
    if (aiMsg.sources.length === 0) {
      aiMsg.sources = extractSources(null)
    }

    if (!aiMsg.content) {
      aiMsg.content = '(空回复)'
    }
  } catch (err) {
    aiMsg.content = `请求失败：${err.message}`
    ElMessage.error('金融助手请求失败')
  } finally {
    aiMsg.streaming = false
    streaming.value = false
    scrollToBottom()
  }
}

onMounted(() => {
  // 启动一个默认会话
  currentTopic.value = '新会话'
})
</script>

<style scoped>
.finance-chat-page {
  display: flex;
  flex-direction: column;
  height: calc(100vh - 100px);
}

.chat-layout {
  flex: 1;
  display: flex;
  gap: 16px;
  min-height: 0;
}

.sidebar {
  width: 240px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  flex-shrink: 0;
}

.sidebar-card {
  border-radius: 10px;
}

.sidebar-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.sidebar-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 15px;
  font-weight: 600;
  color: #303133;
}

.session-list-card {
  border-radius: 10px;
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.session-list-title {
  font-size: 13px;
  font-weight: 600;
  color: #606266;
  margin-bottom: 10px;
}

.session-list {
  flex: 1;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.session-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  border-radius: 8px;
  cursor: pointer;
  font-size: 13px;
  color: #303133;
  transition: all 0.2s;
}

.session-item:hover {
  background: #f0f7ff;
  color: var(--primary-blue);
}

.session-item.active {
  background: #e6f4ff;
  color: var(--primary-blue);
  font-weight: 500;
}

.session-icon {
  flex-shrink: 0;
}

.session-label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.session-empty {
  text-align: center;
  font-size: 12px;
  color: #c0c4cc;
  padding: 20px 0;
}

.main-area {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
}

.config-card {
  border-radius: 8px;
  margin-bottom: 12px;
  flex-shrink: 0;
}

.config-bar {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
}

.config-item {
  display: flex;
  align-items: center;
  gap: 8px;
}

.config-label {
  font-size: 14px;
  color: #606266;
  font-weight: 500;
  white-space: nowrap;
}

.conv-tag {
  max-width: 220px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.chat-container {
  flex: 1;
  overflow-y: auto;
  background: #f5f7fa;
  border-radius: 10px;
  padding: 20px;
  border: 1px solid #e4e7ed;
}

.empty-tip {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 100%;
  color: #c0c4cc;
  gap: 8px;
}

.empty-tip p {
  font-size: 14px;
  margin: 0;
}

.empty-tip .sub-tip {
  font-size: 12px;
  color: #909399;
}

.message-item {
  display: flex;
  gap: 12px;
  margin-bottom: 20px;
}

.message-item.user {
  flex-direction: row-reverse;
}

.avatar {
  flex-shrink: 0;
}

.message-content {
  max-width: 70%;
  display: flex;
  flex-direction: column;
}

.message-item.user .message-content {
  align-items: flex-end;
}

.message-bubble {
  padding: 12px 16px;
  border-radius: 12px;
  font-size: 14px;
  line-height: 1.6;
  word-break: break-word;
}

.message-item.user .message-bubble {
  background: linear-gradient(135deg, #1e95ff, #00d4ff);
  color: #fff;
  border-top-right-radius: 4px;
  white-space: pre-wrap;
}

.message-item.assistant .message-bubble {
  background: #fff;
  color: #303133;
  border: 1px solid #e4e7ed;
  border-top-left-radius: 4px;
}

.markdown-body {
  font-size: 14px;
  line-height: 1.75;
  color: #1f2937;
  word-break: break-word;
}

.markdown-body p {
  margin: 0 0 10px 0;
}

.markdown-body p:last-child {
  margin-bottom: 0;
}

.markdown-body pre {
  background: #1e293b;
  color: #e2e8f0;
  padding: 12px;
  border-radius: 8px;
  overflow-x: auto;
  font-size: 12px;
  margin: 8px 0;
}

.markdown-body code {
  background: #f3f4f6;
  color: #374151;
  padding: 1px 6px;
  border-radius: 4px;
  font-size: 0.9em;
}

.markdown-body pre code {
  background: none;
  color: inherit;
  padding: 0;
}

.markdown-body ul,
.markdown-body ol {
  margin: 8px 0;
  padding-left: 24px;
}

.markdown-body li {
  margin-bottom: 4px;
}

.sources-card {
  margin-top: 12px;
  background: linear-gradient(135deg, #fff7e6 0%, #fff1b8 100%);
  border: 1px solid #ffd591;
  border-radius: 8px;
  padding: 10px 14px;
}

.sources-header {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 600;
  color: #d46b08;
  margin-bottom: 8px;
}

.sources-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.source-item {
  background: rgba(255, 255, 255, 0.7);
  border-radius: 6px;
  padding: 8px 10px;
}

.source-file {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  font-weight: 500;
  color: #614700;
  margin-bottom: 4px;
}

.source-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.source-snippet {
  font-size: 12px;
  color: #595959;
  line-height: 1.5;
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.message-meta {
  margin-top: 4px;
}

.typing-cursor {
  animation: blink 1s step-end infinite;
  font-weight: bold;
  color: #fa8c16;
}

@keyframes blink {
  0%, 50% { opacity: 1; }
  51%, 100% { opacity: 0; }
}

.input-area {
  display: flex;
  gap: 12px;
  align-items: flex-end;
  margin-top: 16px;
  flex-shrink: 0;
}

.input-area .el-textarea {
  flex: 1;
}

.send-btn {
  height: 60px;
  font-size: 15px;
}

:deep(.el-card__body) {
  padding: 14px 20px;
}
</style>
