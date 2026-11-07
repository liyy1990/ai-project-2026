<template>
  <div class="agent-small-tools-page">
    <el-card class="top-bar" shadow="never">
      <div class="bar-row">
        <div class="bar-left">
          <el-icon :size="18" color="#1e5fff"><Tools /></el-icon>
          <span class="bar-title">Agent 小工具（Studio 交互 UI）</span>
          <el-tag type="info" class="bar-tag" style="margin-left: 12px">
            Spring AI Alibaba Studio · /chatui
          </el-tag>
        </div>
        <div class="bar-right">
          <el-tooltip content="刷新 Studio 页面" placement="top">
            <el-button type="primary" plain :icon="Refresh" circle @click="reloadIframe" />
          </el-tooltip>
        </div>
      </div>
      <div class="bar-row bar-row-2">
        <label class="form-label">选择 Agent 工具：</label>
        <el-select
          v-model="selectedAgent"
          placeholder="请选择 Agent 工具"
          style="width: 360px"
          :loading="loading"
          @change="onAgentChange"
        >
          <el-option
            v-for="opt in toolOptions"
            :key="opt.typeCode"
            :label="`${opt.typeName}（${opt.typeCode}）`"
            :value="opt.typeCode"
          />
        </el-select>
        <div v-if="selectedAgent" class="current-info">
          <span class="label-tag">当前 Agent</span>
          <code class="code-chip">{{ selectedAgent }}</code>
        </div>
      </div>
    </el-card>

    <el-card class="iframe-card" shadow="never">
      <div v-loading="iframeLoading" class="iframe-wrapper">
        <iframe
          v-if="iframeSrc"
          :key="iframeKey"
          :src="iframeSrc"
          class="studio-iframe"
          @load="onIframeLoaded"
          @error="onIframeError"
        />
        <el-empty v-else-if="!selectedAgent" description="请先从上方选择一个 Agent 工具" />
        <el-empty v-else description="正在加载 Studio 交互页面..." image-size="80" />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, ref, computed, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import { Tools, Refresh } from '@element-plus/icons-vue'
import { getAgentTools } from '@/api/agent'

const loading = ref(false)
const toolOptions = ref([])
const selectedAgent = ref('')
const iframeLoading = ref(false)
const iframeKey = ref(0)

/**
 * Spring AI Alibaba Studio 后端地址。
 * 注意：必须用绝对地址直接访问 8081，不能走 Vite 代理。
 * 原因：chatui 是 Next.js 应用，其 API 请求（/apps/.../threads、/list-apps、/list-graphs）
 * 使用根路径而非 /chatui 前缀；若通过 Vite 代理，这些根路径请求会被 SPA fallback 返回 index.html，
 * 导致前端 JSON.parse 失败（SyntaxError: Unexpected token '<'）。
 * iframe 跨域加载是允许的（父页面无需 JS 访问 iframe 内部）。
 */
const STUDIO_BASE = 'http://localhost:8081'

const iframeSrc = computed(() => {
  if (!selectedAgent.value) return ''
  return `${STUDIO_BASE}/chatui/index.html?agent=${encodeURIComponent(selectedAgent.value)}`
})

async function loadTools() {
  loading.value = true
  try {
    const res = await getAgentTools()
    const list = Array.isArray(res?.data) ? res.data : []
    toolOptions.value = list
    if (!selectedAgent.value && list.length > 0) {
      // 默认选中第一个 agent（files_agent）
      selectedAgent.value = list[0].typeCode
    }
  } catch (e) {
    ElMessage.error('获取 Agent 工具列表失败：' + (e?.message || e))
  } finally {
    loading.value = false
  }
}

function onAgentChange() {
  // 切 agent 时自动重载 iframe（通过 computed iframeSrc + key 触发）
  iframeKey.value++
  iframeLoading.value = true
}

function reloadIframe() {
  if (!selectedAgent.value) {
    ElMessage.warning('请先选择一个 Agent 工具')
    return
  }
  iframeKey.value++
  iframeLoading.value = true
}

function onIframeLoaded() {
  iframeLoading.value = false
}

function onIframeError() {
  iframeLoading.value = false
  ElMessage.error('Studio 页面加载失败，请确认 ai-agent 服务（8081）已启动并能访问 /chatui')
}

onMounted(() => {
  loadTools()
  // 进入页面即触发一次 key 刷新，保证 iframe 处于 loading 状态
  nextTick(() => {
    if (iframeSrc.value) iframeLoading.value = true
  })
})
</script>

<style scoped>
.agent-small-tools-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
  height: 100%;
}

.top-bar {
  border-radius: 12px;
  padding: 16px 20px;
}

.bar-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.bar-row-2 {
  margin-top: 16px;
  justify-content: flex-start;
}

.bar-left {
  display: flex;
  align-items: center;
  gap: 8px;
}

.bar-title {
  font-size: 16px;
  font-weight: 600;
  color: #1f2937;
}

.bar-tag {
  font-weight: 500;
}

.form-label {
  font-size: 14px;
  color: #606266;
  margin-right: 8px;
}

.current-info {
  display: flex;
  align-items: center;
  gap: 8px;
}

.label-tag {
  font-size: 12px;
  color: #909399;
}

.code-chip {
  display: inline-block;
  background: #f0f6ff;
  color: #1e5fff;
  padding: 3px 10px;
  border-radius: 6px;
  font-family: 'SF Mono', Consolas, 'Courier New', monospace;
  font-size: 12px;
  border: 1px solid #d9e6ff;
}

.iframe-card {
  border-radius: 12px;
  flex: 1;
  min-height: 0;
  display: flex;
  padding: 0;
}

.iframe-card :deep(.el-card__body) {
  flex: 1;
  padding: 0;
  display: flex;
}

.iframe-wrapper {
  flex: 1;
  display: flex;
  position: relative;
  min-height: 620px;
  background: #fff;
  border-radius: 12px;
  overflow: hidden;
}

.studio-iframe {
  width: 100%;
  height: 100%;
  border: 0;
  border-radius: 12px;
  background: #fff;
}
</style>
