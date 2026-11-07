<template>
  <div class="rag-chat-page">
    <!-- 顶部配置栏 -->
    <el-card shadow="never" class="config-card">
      <div class="config-bar">
        <div class="config-item">
          <span class="config-label">会话主题：</span>
          <el-select
            v-model="topicDisplay"
            filterable
            allow-create
            default-first-option
            clearable
            :placeholder="isNewSession ? '（新会话）输入可选主题，或直接发送消息' : '选择已有会话或输入新主题'"
            style="width: 320px"
            :loading="loadingTopics"
            @change="handleTopicChange"
          >
            <el-option
              v-for="item in topicOptions"
              :key="item.conversationId"
              :label="item.label"
              :value="item.fullTopic"
            >
              <div class="topic-option">
                <span class="topic-option-label">{{ item.label }}</span>
                <el-icon
                  class="topic-delete-icon"
                  @click.stop="handleDeleteTopic(item)"
                >
                  <Close />
                </el-icon>
              </div>
            </el-option>
          </el-select>
          <el-tooltip content="新建会话" placement="top">
            <el-button type="primary" :icon="Plus" circle @click="createNewSession" />
          </el-tooltip>
          <el-tag v-if="isNewSession" type="success" effect="light" size="small">
            <el-icon style="margin-right:2px"><Edit /></el-icon>新会话
          </el-tag>
        </div>
        <div class="config-item">
          <span class="config-label">知识库数据源：</span>
          <el-select
            v-model="selectedSources"
            multiple
            filterable
            collapse-tags
            collapse-tags-tooltip
            placeholder="选择数据源文件（不选则不使用RAG）"
            style="width: 320px"
            :loading="loadingSources"
          >
            <el-option
              v-for="item in sourceOptions"
              :key="item.id"
              :label="item.fileName + (item.version ? ' (v' + item.version + ')' : '')"
              :value="item.id"
            >
              <span>{{ item.fileName }}</span>
              <el-tag v-if="item.version" size="small" type="info" effect="plain" style="margin-left: 8px;">{{ item.version }}</el-tag>
            </el-option>
          </el-select>
        </div>
        <el-button :icon="Refresh" @click="loadSources" circle />
        <el-button type="danger" plain :icon="Delete" @click="clearMessages">
          清空对话
        </el-button>
      </div>
    </el-card>

    <!-- 对话区域 -->
    <div class="chat-container" ref="chatContainerRef">
      <div v-if="messages.length === 0" class="empty-tip">
        <el-icon :size="48" color="#c0c4cc"><ChatDotRound /></el-icon>
        <p>开始与AI助手对话，基于知识库获取智能回答</p>
        <p class="sub-tip">
          {{ isNewSession
            ? '当前为新会话，发送消息时自动创建主题'
            : '已选择历史会话，发送消息将延续上下文' }}
        </p>
      </div>

      <div
        v-for="(msg, idx) in messages"
        :key="idx"
        :class="['message-item', msg.role]"
      >
        <div class="avatar">
          <el-avatar :size="36" :style="{ background: msg.role === 'user' ? '#1e95ff' : '#5e72e4' }">
            <el-icon :size="18">
              <User v-if="msg.role === 'user'" />
              <ChatLineSquare v-else />
            </el-icon>
          </el-avatar>
        </div>
        <div class="message-content">
          <div class="message-bubble">
            <template v-if="msg.role === 'assistant'">
              <div class="markdown-body" v-html="renderMarkdown(msg.content)"></div>
            </template>
            <template v-else>
              <span class="message-text">{{ msg.content }}</span>
            </template>
            <span v-if="msg.streaming" class="typing-cursor">|</span>
          </div>
          <div v-if="msg.role === 'user'" class="message-meta">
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
        placeholder="输入您的问题，按 Enter 发送，Shift+Enter 换行"
        resize="none"
        @keydown.enter.exact.prevent="sendMessage"
        :disabled="streaming"
      />
      <el-button
        type="primary"
        :icon="Promotion"
        @click="sendMessage"
        :loading="streaming"
        :disabled="!inputMessage.trim()"
        class="send-btn"
      >
        {{ streaming ? '回答中...' : '发送' }}
      </el-button>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, nextTick, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ChatDotRound, User, ChatLineSquare, Promotion,
  Refresh, Delete, Plus, Edit, Close
} from '@element-plus/icons-vue'
import { ragSession, getRagTopics, getChatHistory, delRagTopic } from '@/api/aiRag'
import { getKnowledgeList } from '@/api/knowledge'
import { useUserStore } from '@/stores/user'
import MarkdownIt from 'markdown-it'

// markdown-it 实例，自定义渲染规则以实现模板样式
const md = new MarkdownIt({
  html: false,
  breaks: true,
  linkify: true,
  typographer: true
})

// 自定义 strong：高亮胶囊样式
md.renderer.rules.strong_open = () => '<strong class="md-strong">'
md.renderer.rules.strong_close = () => '</strong>'

// 自定义 inline code：灰色胶囊样式
md.renderer.rules.code_inline = (tokens, idx) => {
  const token = tokens[idx]
  return `<code class="md-code-inline">${md.utils.escapeHtml(token.content)}</code>`
}

// 自定义 code block：深色背景
md.renderer.rules.code_block = (tokens, idx, options, env, self) => {
  const token = tokens[idx]
  return `<pre class="md-code-block"><code>${md.utils.escapeHtml(token.content)}</code></pre>\n`
}
md.renderer.rules.fence = (tokens, idx, options, env, self) => {
  const token = tokens[idx]
  const lang = token.info ? md.utils.escapeHtml(token.info) : ''
  return `<pre class="md-code-block"><code class="language-${lang}">${md.utils.escapeHtml(token.content)}</code></pre>\n`
}

/**
 * 判断当前行是否是列表/标题/代码块等"结构化"行
 * 这类行后面跟的 \n 不应该被强制替换为 \n\n（以免乱分段）
 */
function isStructureLine(line) {
  if (!line) return false
  const trimmed = line.trim()
  if (!trimmed) return true
  // 编号列表：1、2、... / 1) / 1.
  if (/^(\d+)[、\.\)]\s*./.test(trimmed)) return true
  // 无序列表：- * • ○
  if (/^[-*•○]\s+./.test(trimmed)) return true
  // 标题：# ## ###
  if (/^#{1,6}\s+./.test(trimmed)) return true
  // 代码块围栏：```
  if (/^```/.test(trimmed)) return true
  // 引用块：>
  if (/^>\s./.test(trimmed)) return true
  // 分隔线
  if (/^[-*_]{3,}$/.test(trimmed)) return true
  return false
}

/**
 * 渲染 AI 回复为 Markdown HTML
 * 将"引用了文档：xxx"提取为独立的引用块
 * 智能处理 \n：普通文本行之间的 \n 转为 \n\n，结构化行保持原样，保证列表不被拆散
 */
function renderMarkdown(content) {
  if (!content) return ''
  let text = content
  let refHtml = ''

  // 提取"引用了文档：xxx"部分，渲染为独立引用块
  const refPattern = /(引用了文档[：:]\s*)([^\n]+)/gi
  text = text.replace(refPattern, (match, prefix, docs) => {
    const docList = docs.split(/[,，、\s]+/).filter(Boolean)
    const tags = docList.map(d => `<span class="ref-doc-tag">${d}</span>`).join('')
    refHtml = `<div class="ref-doc-block"><span class="ref-doc-label">📄 引用文档</span><div class="ref-doc-tags">${tags}</div></div>`
    return ''
  })

  // 统一换行符
  text = text.replace(/\r\n/g, '\n')

  // 智能分段：按行遍历决定 \n 还是 \n\n
  const lines = text.split('\n')
  const output = []
  // 代码块标记，内部不做任何转换
  let inCodeBlock = false
  for (let i = 0; i < lines.length; i++) {
    const line = lines[i]
    output.push(line)
    if (i === lines.length - 1) continue

    const trimmed = line.trim()
    if (/^```/.test(trimmed)) inCodeBlock = !inCodeBlock

    if (inCodeBlock) continue

    const nextLine = lines[i + 1]
    const nextTrimmed = nextLine.trim()
    const currStruct = isStructureLine(line)
    const nextStruct = isStructureLine(nextLine)

    // 空行：下一行非空 → 作为段落分隔 \n\n（已被 split 拆分，空行单独一行即 \n\n）
    if (trimmed === '') continue

    // 结构化行 → 下一行结构化或空 → 单 \n（markdown 本身会分段）
    if (currStruct || nextStruct) continue

    // 两个都是普通非空文本行 → 判断当前行是否是"段落结束句"
    // 句号/问号/感叹号/冒号结尾 → 段落分隔用 \n\n
    // 否则 → 单 \n（breaks:true 会转 <br>）
    const isSentenceEnd = /[。！？!?；;：:…]/.test(trimmed.slice(-1))
    const nextIsSentenceStart = nextTrimmed && /^[\d一二三四五六七八九十]/.test(nextTrimmed)

    if (isSentenceEnd || nextIsSentenceStart) {
      output.push('')  // 插入一个空行 = \n\n
    }
  }
  text = output.join('\n')

  const markdownHtml = md.render(text)
  return markdownHtml + refHtml
}

const TOPIC_SEPARATOR = '__$$__'

const userStore = useUserStore()

/** 下拉选中值（是 fullTopic = 显示部分 + 分隔符 + uuid，或空） */
const topicDisplay = ref('')
const inputMessage = ref('')
const streaming = ref(false)
const messages = ref([])
const selectedSources = ref([])
const sourceOptions = ref([])
const loadingSources = ref(false)
const topicOptions = ref([])
const loadingTopics = ref(false)
const chatContainerRef = ref(null)

/** 是否是新会话模式（true：新会话；false：正在使用历史会话） */
const isNewSession = ref(true)

/** 当前激活的完整 conversationId（来自 ragTopics，格式=topic+userName，用于 getChatHistory） */
const activeConversationId = ref(null)
/** 当前激活的完整 topic（格式=显示部分 + 分隔符 + uuid，用于 ragSession 传参） */
const activeFullTopic = ref('')

function getUserName() {
  return userStore.userInfo?.userName || ''
}

function generateUuid() {
  if (window.crypto?.randomUUID) return window.crypto.randomUUID()
  return 'id-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 10)
}

/**
 * 从完整 conversationId 中：
 *   1）去掉尾部 userName → fullTopic
 *   2）从 fullTopic 中按分隔符截断前半段 → 显示 label
 * conversationId = fullTopic + userName = (label + sep + uuid) + userName
 */
function parseConversationId(conversationId) {
  const userName = getUserName()
  let fullTopic = conversationId
  if (userName && conversationId.endsWith(userName)) {
    fullTopic = conversationId.slice(0, -userName.length)
  }
  let label = fullTopic
  if (fullTopic.includes(TOPIC_SEPARATOR)) {
    label = fullTopic.split(TOPIC_SEPARATOR)[0]
  }
  return { fullTopic, label }
}

/**
 * 加载会话主题列表
 * @param {Object} options
 * @param {boolean} options.autoSelectLatest 加载成功后是否自动选中最新一条（倒序第一条）并加载历史
 */
async function loadTopics({ autoSelectLatest = false } = {}) {
  loadingTopics.value = true
  try {
    const res = await getRagTopics()
    const list = Array.isArray(res) ? res : (res.data || [])
    // 后端返回的顺序是追加顺序，最新的在数组最后。这里整体 reverse 后，下拉展示倒序（最新在前）
    const reversed = (list || []).slice().reverse()
    topicOptions.value = reversed.map(conversationId => {
      const { fullTopic, label } = parseConversationId(conversationId)
      return { conversationId, fullTopic, label }
    })

    if (autoSelectLatest && topicOptions.value.length > 0) {
      const latest = topicOptions.value[0]
      isNewSession.value = false
      activeFullTopic.value = latest.fullTopic
      activeConversationId.value = latest.conversationId
      topicDisplay.value = latest.fullTopic
      await loadChatHistory(latest.conversationId)
    }
  } catch {
    topicOptions.value = []
  } finally {
    loadingTopics.value = false
  }
}

/** 切换到历史会话（fullTopic 来自下拉 value） */
async function handleTopicChange(fullTopic) {
  if (!fullTopic) {
    // 清空：当作新会话
    createNewSession(false)
    return
  }
  const matched = topicOptions.value.find(t => t.fullTopic === fullTopic)
  if (matched) {
    // 历史会话
    isNewSession.value = false
    activeFullTopic.value = matched.fullTopic
    activeConversationId.value = matched.conversationId
    // topicDisplay 绑定的是 fullTopic，回显会直接显示 label（来自下拉 option label）
    topicDisplay.value = matched.fullTopic
    // 加载历史消息
    await loadChatHistory(matched.conversationId)
  } else {
    // 用户 allow-create 输入了新自定义值 → 新会话
    isNewSession.value = true
    activeFullTopic.value = ''
    activeConversationId.value = null
    messages.value = []
  }
}

/** 新建会话（点击"+"按钮 / 清空下拉） */
function createNewSession(showTip = true) {
  if (streaming.value) {
    ElMessage.warning('请等待当前回答完成')
    return
  }
  isNewSession.value = true
  topicDisplay.value = ''
  activeFullTopic.value = ''
  activeConversationId.value = null
  messages.value = []
  if (showTip) ElMessage.success('已切换到新会话')
}

/** 删除会话主题 */
async function handleDeleteTopic(item) {
  try {
    await ElMessageBox.confirm(`确定删除会话「${item.label}」吗？`, '删除确认', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning',
      confirmButtonClass: 'el-button--danger'
    })
    await delRagTopic(item.fullTopic)
    ElMessage.success('删除成功')
    // 如果删除的是当前选中的会话，切换到新会话
    if (activeFullTopic.value === item.fullTopic) {
      createNewSession(false)
    }
    // 刷新主题列表
    await loadTopics()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('删除会话失败')
    }
  }
}

async function loadChatHistory(conversationId) {
  try {
    const res = await getChatHistory(conversationId)
    const list = Array.isArray(res) ? res : (res.data || [])

    if (!list || list.length === 0) {
      messages.value = []
      ElMessage.info('该会话暂无历史消息')
      return
    }

    messages.value = list.map(msg => {
      const content = msg.content || msg.text || msg.getContent || ''
      const msgType = (msg.messageType || msg.type || msg.role || '').toUpperCase()
      const role = msgType.includes('USER') ? 'user'
        : msgType.includes('ASSISTANT') ? 'assistant'
        : msgType.includes('SYSTEM') ? 'assistant'
        : 'assistant'
      return {
        role,
        content: typeof content === 'string' ? content : JSON.stringify(content),
        time: '',
        streaming: false
      }
    }).filter(m => m.content)

    scrollToBottom()
    ElMessage.success(`已加载 ${messages.value.length} 条历史消息`)
  } catch {
    messages.value = []
    ElMessage.error('加载历史消息失败')
  }
}

async function loadSources() {
  loadingSources.value = true
  try {
    const res = await getKnowledgeList({ pageNum: 1, pageSize: 1000 })
    const list = res.data?.data || res.data || []
    sourceOptions.value = Array.isArray(list) ? list : []
  } catch {
    sourceOptions.value = []
  } finally {
    loadingSources.value = false
  }
}

function formatTime() {
  const now = new Date()
  return `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}:${String(now.getSeconds()).padStart(2, '0')}`
}

function scrollToBottom() {
  nextTick(() => {
    if (chatContainerRef.value) {
      chatContainerRef.value.scrollTop = chatContainerRef.value.scrollHeight
    }
  })
}

function clearMessages() {
  if (streaming.value) {
    ElMessage.warning('请等待当前回答完成')
    return
  }
  createNewSession(false)
  ElMessage.info('已清空对话')
}

/**
 * 计算发送消息时使用的完整 topic
 * 规则：
 *  1) 如果是历史会话（activeFullTopic 有值）→ 直接使用 activeFullTopic
 *  2) 如果是新会话：
 *     - topicDisplay（用户可选主题）不为空 → prefix = topicDisplay
 *     - 否则 → prefix = 用户消息 text
 *     → effectiveFullTopic = prefix + 分隔符 + uuid
 */
function buildEffectiveTopic(text) {
  if (!isNewSession.value && activeFullTopic.value) {
    return activeFullTopic.value
  }
  const prefix = (topicDisplay.value && topicDisplay.value.trim())
    ? topicDisplay.value.trim()
    : text
  const uuid = generateUuid()
  return `${prefix}${TOPIC_SEPARATOR}${uuid}`
}

async function sendMessage() {
  const text = inputMessage.value.trim()
  if (!text || streaming.value) return

  const effectiveFullTopic = buildEffectiveTopic(text)

  // 添加用户消息
  messages.value.push({
    role: 'user',
    content: text,
    time: formatTime(),
    streaming: false
  })

  inputMessage.value = ''
  scrollToBottom()

  // 添加AI占位消息
  const aiMsg = reactive({
    role: 'assistant',
    content: '',
    streaming: true
  })
  messages.value.push(aiMsg)
  scrollToBottom()

  streaming.value = true

  try {
    const response = await ragSession({
      message: text,
      topic: effectiveFullTopic,
      sources: selectedSources.value.length > 0
        ? selectedSources.value
            .map(id => sourceOptions.value.find(s => s.id === id)?.fileName)
            .filter(Boolean)
        : undefined
    })

    if (!response.ok) {
      throw new Error(`HTTP ${response.status}`)
    }

    const reader = response.body.getReader()
    const decoder = new TextDecoder('utf-8')
    let buffer = ''

    while (true) {
      const { done, value } = await reader.read()
      if (done) break

      buffer += decoder.decode(value, { stream: true })

      const lines = buffer.split('\n')
      buffer = lines.pop() || ''

      for (const line of lines) {
        // 保留原始行内容（不去首尾空白），以保留 \n 信息
        if (!line.trim()) continue
        if (line.startsWith('data:')) {
          const data = line.slice(5)
          if (data === '[DONE]') continue
          try {
            const parsed = JSON.parse(data)
            aiMsg.content += typeof parsed === 'string' ? parsed : JSON.stringify(parsed)
          } catch {
            aiMsg.content += data
          }
        } else {
          // 非 SSE 格式的纯文本行，保留原始内容
          aiMsg.content += line + '\n'
        }
        scrollToBottom()
      }
    }

    if (buffer.trim()) {
      if (buffer.startsWith('data:')) {
        const data = buffer.slice(5)
        if (data !== '[DONE]') {
          try {
            const parsed = JSON.parse(data)
            aiMsg.content += typeof parsed === 'string' ? parsed : JSON.stringify(parsed)
          } catch {
            aiMsg.content += data
          }
        }
      } else {
        aiMsg.content += buffer
      }
    }

    if (!aiMsg.content) {
      aiMsg.content = '(空回复)'
    }

    // 新会话首次发送成功后，固化当前的 fullTopic
    if (isNewSession.value) {
      isNewSession.value = false
      activeFullTopic.value = effectiveFullTopic
      activeConversationId.value = null
    }

    // 发送成功后刷新主题列表（新会话可出现在下次下拉中）
    await loadTopics()
  } catch (error) {
    aiMsg.content = `请求失败: ${error.message}`
    ElMessage.error('RAG会话请求失败')
  } finally {
    aiMsg.streaming = false
    streaming.value = false
    scrollToBottom()
  }
}

onMounted(async () => {
  // 初始化页面时：默认选中最新一条会话主题（倒序第一条），并加载其历史消息
  await loadTopics({ autoSelectLatest: true })
  loadSources()
})
</script>

<style scoped>
.rag-chat-page {
  display: flex;
  flex-direction: column;
  height: calc(100vh - 100px);
}

.config-card {
  border-radius: 8px;
  margin-bottom: 16px;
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
  white-space: nowrap;
  font-weight: 500;
}

.chat-container {
  flex: 1;
  overflow-y: auto;
  background: #f5f7fa;
  border-radius: 8px;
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

/* Markdown 渲染样式 - 模板风格 */
.markdown-body {
  font-size: 14px;
  line-height: 1.75;
  color: #1f2937;
  word-break: break-word;
}

.markdown-body p {
  margin: 0 0 12px 0;
}

.markdown-body p:last-child {
  margin-bottom: 0;
}

/* 加粗 - 红色高亮胶囊 */
.markdown-body .md-strong {
  display: inline;
  background: linear-gradient(135deg, #fee2e2 0%, #fecaca 100%);
  color: #dc2626;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 6px;
  margin: 0 2px;
  font-size: 0.95em;
}

.markdown-body em {
  font-style: italic;
  color: #374151;
}

.markdown-body h1,
.markdown-body h2,
.markdown-body h3,
.markdown-body h4 {
  margin: 16px 0 10px;
  font-weight: 700;
  color: #111827;
  line-height: 1.4;
}

.markdown-body h1 { font-size: 18px; }
.markdown-body h2 { font-size: 16px; }
.markdown-body h3 { font-size: 15px; }

/* 列表 - 模板风格缩进 */
.markdown-body ul,
.markdown-body ol {
  margin: 8px 0 12px 0;
  padding-left: 24px;
}

.markdown-body li {
  margin-bottom: 6px;
  line-height: 1.75;
  padding-left: 4px;
  color: #374151;
}

.markdown-body li:last-child {
  margin-bottom: 0;
}

/* 二级嵌套列表 - 缩进4字符，空心圆 */
.markdown-body ul ul,
.markdown-body ol ol,
.markdown-body ul ol,
.markdown-body ol ul {
  padding-left: 32px;
  margin: 4px 0 6px 0;
  list-style-type: circle;
}

/* 三级及更深嵌套 - 缩进6字符，实心圆点 */
.markdown-body ul ul ul,
.markdown-body ol ol ol,
.markdown-body ul ol ul,
.markdown-body ol ul ol,
.markdown-body ul ul ol,
.markdown-body ol ol ul,
.markdown-body ul ol ol,
.markdown-body ol ul ul {
  padding-left: 40px;
  list-style-type: disc;
}

/* 有序列表嵌套保持数字 */
.markdown-body ol ol {
  list-style-type: decimal;
}

/* 行内代码 - 灰色胶囊 */
.markdown-body .md-code-inline {
  background: #f3f4f6;
  color: #374151;
  padding: 2px 8px;
  border-radius: 6px;
  font-size: 0.9em;
  font-family: 'SF Mono', 'Menlo', 'Monaco', 'Consolas', monospace;
  margin: 0 1px;
  border: 1px solid #e5e7eb;
}

/* 代码块 - 深色风格 */
.markdown-body .md-code-block {
  background: #1e293b;
  color: #e2e8f0;
  padding: 14px 16px;
  border-radius: 10px;
  overflow-x: auto;
  margin: 12px 0;
  font-size: 13px;
  line-height: 1.6;
  font-family: 'SF Mono', 'Menlo', 'Monaco', 'Consolas', monospace;
  border: 1px solid #334155;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
}

.markdown-body .md-code-block code {
  background: none;
  color: inherit;
  padding: 0;
  font-size: inherit;
}

.markdown-body pre {
  background: transparent;
  padding: 0;
  margin: 0;
}

.markdown-body blockquote {
  border-left: 4px solid #1e95ff;
  background: #f0f7ff;
  padding: 8px 12px;
  margin: 8px 0;
  border-radius: 0 4px 4px 0;
  color: #555;
}

.markdown-body a {
  color: #1e95ff;
  text-decoration: none;
}

.markdown-body a:hover {
  text-decoration: underline;
}

.markdown-body table {
  border-collapse: collapse;
  margin: 8px 0;
  width: 100%;
}

.markdown-body th,
.markdown-body td {
  border: 1px solid #e4e7ed;
  padding: 6px 12px;
  text-align: left;
}

.markdown-body th {
  background: #f5f7fa;
  font-weight: 600;
}

/* 引用文档块 */
.ref-doc-block {
  background: linear-gradient(135deg, #f0f7ff 0%, #e8f4fd 100%);
  border: 1px solid #d0e6ff;
  border-left: 4px solid #1e95ff;
  border-radius: 8px;
  padding: 10px 14px;
  margin: 12px 0 4px 0;
}

.ref-doc-label {
  font-size: 12px;
  font-weight: 600;
  color: #1e95ff;
  display: flex;
  align-items: center;
  gap: 4px;
  margin-bottom: 8px;
  letter-spacing: 0.5px;
}

.ref-doc-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.ref-doc-tag {
  background: #fff;
  border: 1px solid #d0e6ff;
  color: #1e95ff;
  font-size: 12px;
  padding: 3px 10px;
  border-radius: 12px;
  transition: all 0.2s;
  cursor: default;
}

.ref-doc-tag:hover {
  background: #e6f4ff;
  border-color: #1e95ff;
}

.message-meta {
  margin-top: 4px;
}

.typing-cursor {
  animation: blink 1s step-end infinite;
  font-weight: bold;
  color: #1e95ff;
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

.topic-option {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
}

.topic-option-label {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.topic-delete-icon {
  color: #c0c4cc;
  margin-left: 8px;
  flex-shrink: 0;
  transition: color 0.2s;
}

.topic-delete-icon:hover {
  color: #f56c6c;
}
</style>
