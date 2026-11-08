<template>
  <div class="knowledge-list-container">
    <el-card class="filter-card">
      <el-form :model="searchForm" inline class="search-form">
        <el-form-item label="文件名">
          <el-input
            v-model="searchForm.fileName"
            placeholder="请输入文件名"
            clearable
            style="width: 200px"
          />
        </el-form-item>
        <el-form-item label="文件类型">
          <el-select
            v-model="searchForm.fileType"
            placeholder="全部类型"
            clearable
            style="width: 140px"
          >
            <el-option
              v-for="opt in FILE_TYPE_OPTIONS"
              :key="opt.code"
              :label="opt.label"
              :value="opt.code"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card class="upload-card">
      <div class="upload-type-row">
        <span class="upload-type-label">文件类型：</span>
        <el-radio-group v-model="uploadForm.fileType">
          <el-radio-button
            v-for="opt in FILE_TYPE_OPTIONS"
            :key="opt.code"
            :value="opt.code"
          >
            {{ opt.label }}
          </el-radio-button>
        </el-radio-group>
        <span class="upload-type-hint">本次选择的所有文件将归入「{{ getFileTypeLabel(uploadForm.fileType) }}」</span>
      </div>

      <el-upload
        ref="uploadRef"
        v-model:file-list="uploadFileList"
        :auto-upload="false"
        :show-file-list="false"
        :before-upload="() => false"
        :on-change="handleFileChange"
        :on-exceed="handleExceed"
        :accept="TIKA_ACCEPT"
        multiple
        drag
        class="upload-dragger"
      >
        <el-icon class="upload-icon"><UploadFilled /></el-icon>
        <div class="el-upload__text">将文件拖到此处，或<em>点击选择文件</em></div>
        <template #tip>
          <div class="upload-tip">
            支持 Tika 解析的文件类型：PDF、Word(doc/docx)、Excel(xls/xlsx)、PPT(ppt/pptx)、TXT、MD、HTML、XML、CSV、JSON、RTF、ODT/ODS/ODP 等，单个文件不超过 100MB
          </div>
        </template>
      </el-upload>

      <div v-if="uploadFileList.length > 0" class="preview-section">
        <div class="preview-header">
          <span class="preview-title">待上传文件（{{ uploadFileList.length }} 个）</span>
          <div class="preview-actions">
            <el-button type="primary" :loading="uploading" @click="handleStartUpload">
              开始上传
            </el-button>
            <el-button @click="handleClearFiles">清空</el-button>
          </div>
        </div>
        <el-table :data="uploadFileList" border stripe size="small" style="width: 100%">
          <el-table-column type="index" label="#" width="50" align="center" />
          <el-table-column label="文件名" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">
              <el-icon class="file-type-icon" :color="getFileTypeColor(row.name)">
                <Document />
              </el-icon>
              <span class="preview-file-name">{{ row.name }}</span>
            </template>
          </el-table-column>
          <el-table-column label="大小" width="120" align="center">
            <template #default="{ row }">
              {{ formatFileSize(row.size) }}
            </template>
          </el-table-column>
          <el-table-column label="类型" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="getFileTypeTag(row.name)" size="small" effect="plain">
                {{ getFileExtension(row.name) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="getUploadStatusType(row.status)" size="small">
                {{ getUploadStatusText(row.status) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="80" align="center">
            <template #default="{ row, $index }">
              <el-button
                type="danger"
                link
                size="small"
                :disabled="row.status === 'uploading'"
                @click="handleRemoveFile($index)"
              >
                移除
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </el-card>

    <el-card class="table-card">
      <div class="table-header">
        <h3 class="table-title">知识库文件列表</h3>
        <div class="table-actions">
          <el-button
            type="danger"
            :icon="Delete"
            :disabled="selectedIds.length === 0"
            @click="handleBatchDelete"
          >
            批量删除
          </el-button>
          <el-button
            :icon="Download"
            :disabled="selectedIds.length === 0"
            @click="handleBatchDownload"
          >
            批量下载
          </el-button>
        </div>
      </div>

      <el-table
        :data="tableData"
        v-loading="loading"
        border
        stripe
        style="width: 100%"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="50" align="center" />
        <el-table-column type="index" label="序号" width="60" align="center" />
        <el-table-column prop="fileName" label="文件名" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="file-name">{{ row.fileName }}</span>
            <el-tag v-if="row.version" size="small" type="info" effect="plain" style="margin-left: 8px;">{{ row.version }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="fileType" label="文件类型" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="getFileTypeTagType(row.fileType)" size="small" effect="light">
              {{ getFileTypeLabel(row.fileType) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="url" label="文件路径" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="cell-pre">{{ row.url || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="vectorIds" label="向量分块数" width="100" align="center">
          <template #default="{ row }">
            {{ row.vectorIds ? row.vectorIds.split(',').length : 0 }}
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="上传时间" min-width="170">
          <template #default="{ row }">
            {{ formatTime(row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="handleDownload(row)">
              下载
            </el-button>
            <el-button type="danger" link size="small" @click="handleDelete(row)">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrapper">
        <el-pagination
          :current-page="pagination.pageNum"
          :page-size="pagination.pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="pagination.total"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @update:current-page="handleCurrentChange"
          @update:page-size="handleSizeChange"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Delete, Download, UploadFilled, Document } from '@element-plus/icons-vue'
import { getKnowledgeList, deleteKnowledge, downloadKnowledge, uploadFiles } from '@/api/knowledge'

const loading = ref(false)
const uploading = ref(false)
const selectedIds = ref([])
const uploadRef = ref(null)
const uploadFileList = ref([])

const MAX_FILE_SIZE = 100 * 1024 * 1024

// 文件类型选项（与后端 FileTypeEnum 保持一致）
const FILE_TYPE_OPTIONS = [
  { code: '01', label: '知识库' },
  { code: '02', label: '简历' },
  { code: '03', label: '金融模块' }
]

const FILE_TYPE_TAG_MAP = {
  '01': 'primary',
  '02': 'success',
  '03': 'warning'
}

// Tika 支持的文件扩展名
const TIKA_EXTENSIONS = [
  'pdf', 'doc', 'docx', 'xls', 'xlsx', 'ppt', 'pptx',
  'txt', 'log', 'md', 'csv', 'json', 'xml', 'html', 'htm',
  'rtf', 'odt', 'ods', 'odp', 'epub', 'msg', 'eml'
]

// el-upload accept 属性值
const TIKA_ACCEPT = TIKA_EXTENSIONS.map((ext) => '.' + ext).join(',')

const searchForm = reactive({
  fileName: '',
  fileType: ''
})

const uploadForm = reactive({
  fileType: '01'
})

const pagination = reactive({
  pageNum: 1,
  pageSize: 10,
  total: 0
})

const tableData = ref([])

function formatTime(time) {
  if (!time) return '-'
  const d = new Date(time)
  if (isNaN(d.getTime())) return time
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

function formatFileSize(bytes) {
  if (!bytes || bytes === 0) return '0 B'
  const units = ['B', 'KB', 'MB', 'GB']
  let i = 0
  let size = bytes
  while (size >= 1024 && i < units.length - 1) {
    size /= 1024
    i++
  }
  return `${size.toFixed(i === 0 ? 0 : 2)} ${units[i]}`
}

function getFileExtension(filename) {
  const parts = filename.split('.')
  return parts.length > 1 ? parts.pop().toUpperCase() : 'FILE'
}

function getFileTypeColor(filename) {
  const ext = getFileExtension(filename).toLowerCase()
  const colorMap = {
    pdf: '#f56c6c', doc: '#409eff', docx: '#409eff',
    xls: '#67c23a', xlsx: '#67c23a',
    ppt: '#e6a23c', pptx: '#e6a23c',
    txt: '#909399', md: '#909399', log: '#909399',
    html: '#9c27b0', htm: '#9c27b0', xml: '#9c27b0',
    csv: '#67c23a', json: '#e6a23c'
  }
  return colorMap[ext] || '#909399'
}

function getFileTypeTag(filename) {
  const ext = getFileExtension(filename).toLowerCase()
  if (['pdf'].includes(ext)) return 'danger'
  if (['doc', 'docx'].includes(ext)) return ''
  if (['xls', 'xlsx', 'csv'].includes(ext)) return 'success'
  if (['ppt', 'pptx'].includes(ext)) return 'warning'
  if (['html', 'htm', 'xml', 'json'].includes(ext)) return 'info'
  return 'info'
}

function getFileTypeLabel(code) {
  if (!code) return '-'
  return FILE_TYPE_OPTIONS.find((opt) => opt.code === code)?.label || code
}

function getFileTypeTagType(code) {
  return FILE_TYPE_TAG_MAP[code] || 'info'
}

function getUploadStatusType(status) {
  const map = { pending: 'info', uploading: 'warning', success: 'success', error: 'danger' }
  return map[status] || 'info'
}

function getUploadStatusText(status) {
  const map = { pending: '待上传', uploading: '上传中', success: '已完成', error: '失败' }
  return map[status] || '待上传'
}

function isTikaSupported(filename) {
  const ext = filename.split('.').pop()?.toLowerCase()
  return TIKA_EXTENSIONS.includes(ext)
}

function validateFile(file) {
  if (!isTikaSupported(file.name)) {
    ElMessage.error(`不支持的文件类型：${file.name}（仅支持 ${TIKA_EXTENSIONS.join('、')} 等格式）`)
    return false
  }
  if (file.size > MAX_FILE_SIZE) {
    ElMessage.error(`文件超过 100MB 限制：${file.name}`)
    return false
  }
  return true
}

async function loadData() {
  loading.value = true
  try {
    const body = {
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize
    }
    if (searchForm.fileName) body.fileName = searchForm.fileName
    if (searchForm.fileType) body.fileType = searchForm.fileType
    const res = await getKnowledgeList(body)
    tableData.value = res.data?.data || []
    pagination.total = res.data?.total || 0
  } catch (e) {
  } finally {
    loading.value = false
  }
}

function handleCurrentChange(val) {
  pagination.pageNum = val
  loadData()
}

function handleSizeChange(val) {
  pagination.pageSize = val
  pagination.pageNum = 1
  loadData()
}

function handleSearch() {
  pagination.pageNum = 1
  loadData()
}

function handleReset() {
  searchForm.fileName = ''
  searchForm.fileType = ''
  handleSearch()
}

function handleSelectionChange(rows) {
  selectedIds.value = rows.map((r) => r.id)
}

function handleFileChange(file, fileList) {
  if (!validateFile(file.raw)) {
    uploadFileList.value = fileList.filter((f) => f.uid !== file.uid)
    return
  }
  file.status = 'pending'
  uploadFileList.value = fileList
}

function handleExceed(files) {
  ElMessage.warning(`一次最多选择 20 个文件，本次选择了 ${files.length} 个`)
}

function handleRemoveFile(index) {
  uploadFileList.value.splice(index, 1)
}

function handleClearFiles() {
  uploadFileList.value = []
}

async function handleStartUpload() {
  const pendingFiles = uploadFileList.value.filter((f) => f.status === 'pending' || f.status === 'error')
  if (pendingFiles.length === 0) {
    ElMessage.warning('没有待上传的文件')
    return
  }
  uploading.value = true
  try {
    pendingFiles.forEach((f) => (f.status = 'uploading'))
    const rawFiles = pendingFiles.map((f) => f.raw)
    const res = await uploadFiles(rawFiles, uploadForm.fileType)
    const successCount = res.data?.length || 0
    pendingFiles.forEach((f) => (f.status = 'success'))
    ElMessage.success(`上传成功：${successCount} 个文件`)
    loadData()
    setTimeout(() => {
      uploadFileList.value = []
    }, 2000)
  } catch (err) {
    pendingFiles.forEach((f) => (f.status = 'error'))
    ElMessage.error(err?.message || '上传失败')
  } finally {
    uploading.value = false
  }
}

async function handleBatchDelete() {
  if (selectedIds.value.length === 0) return
  try {
    await ElMessageBox.confirm(
      `确定要删除选中的 ${selectedIds.value.length} 个文件吗？此操作不可恢复。`,
      '提示',
      { type: 'warning' }
    )
    await deleteKnowledge(selectedIds.value)
    ElMessage.success('删除成功')
    selectedIds.value = []
    loadData()
  } catch (e) {
  }
}

async function handleDelete(row) {
  if (!row) return
  try {
    await ElMessageBox.confirm(`确定要删除文件「${row.fileName}」吗？`, '提示', { type: 'warning' })
    await deleteKnowledge([row.id])
    ElMessage.success('删除成功')
    loadData()
  } catch (e) {
  }
}

async function handleDownload(row) {
  if (!row) return
  try {
    await downloadKnowledge([row.id])
    ElMessage.success(`开始下载：${row.fileName}`)
  } catch (e) {
  }
}

async function handleBatchDownload() {
  if (selectedIds.value.length === 0) return
  try {
    await downloadKnowledge(selectedIds.value)
    ElMessage.success(`开始下载 ${selectedIds.value.length} 个文件`)
  } catch (e) {
  }
}

onMounted(() => {
  loadData()
})
</script>

<style scoped>
.knowledge-list-container {
  padding: 4px;
}

.filter-card {
  margin-bottom: 16px;
  border-radius: 10px;
}

.search-form {
  display: flex;
  flex-wrap: wrap;
  gap: 0;
}

.upload-card {
  margin-bottom: 16px;
  border-radius: 10px;
}

.upload-dragger {
  width: 100%;
}

.upload-type-row {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.upload-type-label {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
}

.upload-type-hint {
  font-size: 12px;
  color: #909399;
}

.upload-dragger :deep(.el-upload-dragger) {
  width: 100%;
  padding: 30px 20px;
}

.upload-icon {
  font-size: 48px;
  color: #409eff;
  margin-bottom: 8px;
}

.upload-tip {
  font-size: 12px;
  color: #909399;
  margin-top: 8px;
  line-height: 1.6;
}

.preview-section {
  margin-top: 16px;
}

.preview-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}

.preview-title {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
}

.preview-actions {
  display: flex;
  gap: 10px;
}

.preview-file-name {
  margin-left: 6px;
  vertical-align: middle;
}

.file-type-icon {
  vertical-align: middle;
  font-size: 16px;
}

.table-card {
  border-radius: 10px;
}

.table-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
}

.table-title {
  font-size: 16px;
  font-weight: 600;
  color: #303133;
  margin: 0;
}

.table-actions {
  display: flex;
  gap: 10px;
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: 20px;
}

:deep(.el-table th.el-table__cell) {
  background-color: #f5f7fa !important;
  color: #303133;
  font-weight: 600;
}

.file-name {
  color: #303133;
  font-weight: 500;
}

.cell-pre {
  display: inline-block;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-family: 'Menlo', 'Monaco', 'Courier New', monospace;
  font-size: 12px;
  color: #606266;
  line-height: 1.5;
  vertical-align: middle;
}
</style>
