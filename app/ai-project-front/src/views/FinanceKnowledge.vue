<template>
  <div class="finance-knowledge-container">
    <el-card class="header-card">
      <div class="header-bar">
        <div class="header-left">
          <el-icon :size="22" color="var(--primary-blue)"><Reading /></el-icon>
          <h2 class="page-title">金融知识库</h2>
          <el-tag type="success" effect="light" size="small" class="collection-tag">
            <el-icon style="margin-right: 2px; font-size: 12px;"><Coin /></el-icon>
            专属 Milvus Collection：finance_vector_store
          </el-tag>
        </div>
        <div class="header-right">
          <el-tag type="info" effect="plain" size="small">
            支持分类：PRODUCT 金融产品 / REGULATION 监管制度 / LENDING 助贷业务
          </el-tag>
        </div>
      </div>
    </el-card>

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
        <el-form-item label="分类">
          <el-select v-model="searchForm.category" placeholder="全部分类" clearable style="width: 180px">
            <el-option label="PRODUCT 金融产品" value="PRODUCT" />
            <el-option label="REGULATION 监管制度" value="REGULATION" />
            <el-option label="LENDING 助贷业务" value="LENDING" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card class="upload-card">
      <div class="upload-header">
        <span class="upload-title">文件上传</span>
        <div class="upload-config">
          <span class="config-label">上传分类：</span>
          <el-select v-model="uploadCategory" style="width: 200px" size="small">
            <el-option label="PRODUCT 金融产品" value="PRODUCT" />
            <el-option label="REGULATION 监管制度" value="REGULATION" />
            <el-option label="LENDING 助贷业务" value="LENDING" />
          </el-select>
        </div>
      </div>
      <el-upload
        ref="uploadRef"
        v-model:file-list="uploadFileList"
        :auto-upload="false"
        :show-file-list="false"
        :before-upload="() => false"
        :on-change="handleFileChange"
        multiple
        drag
        class="upload-dragger"
      >
        <el-icon class="upload-icon"><UploadFilled /></el-icon>
        <div class="el-upload__text">将金融文档拖到此处，或<em>点击选择文件</em></div>
        <template #tip>
          <div class="upload-tip">
            支持 PDF / Word / Excel / PPT / TXT / MD / HTML / CSV 等格式，单个文件不超过 100MB
          </div>
        </template>
      </el-upload>

      <div v-if="uploadFileList.length > 0" class="preview-section">
        <div class="preview-header">
          <span class="preview-title">待上传文件（{{ uploadFileList.length }} 个） · 分类：{{ uploadCategory }}</span>
          <div class="preview-actions">
            <el-button type="primary" :loading="uploading" @click="handleStartUpload">
              开始上传
            </el-button>
            <el-button @click="handleClearFiles">清空</el-button>
          </div>
        </div>
        <el-table :data="uploadFileList" border stripe size="small" style="width: 100%">
          <el-table-column type="index" label="#" width="50" align="center" />
          <el-table-column label="文件名" min-width="220" show-overflow-tooltip>
            <template #default="{ row }">
              <el-icon class="file-type-icon"><Document /></el-icon>
              <span class="preview-file-name">{{ row.name }}</span>
            </template>
          </el-table-column>
          <el-table-column label="大小" width="120" align="center">
            <template #default="{ row }">
              {{ formatFileSize(row.size) }}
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
            <template #default="{ $index }">
              <el-button type="danger" link size="small" @click="handleRemoveFile($index)">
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
          </template>
        </el-table-column>
        <el-table-column prop="fileType" label="分类" width="150" align="center">
          <template #default="{ row }">
            <el-tag :type="getCategoryTagType(row.fileType)" size="small" effect="light">
              {{ getCategoryLabel(row.fileType) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="chunkCount" label="分块数" width="100" align="center" />
        <el-table-column prop="createUser" label="上传人" width="120" align="center" />
        <el-table-column prop="createTime" label="上传时间" min-width="170">
          <template #default="{ row }">
            {{ formatTime(row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right" align="center">
          <template #default="{ row }">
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
import { Search, Refresh, Delete, UploadFilled, Document, Reading, Coin } from '@element-plus/icons-vue'
import { financeUploadFiles, financeKnowledgePage, financeKnowledgeDelete } from '@/api/finance'

const loading = ref(false)
const uploading = ref(false)
const selectedIds = ref([])
const uploadRef = ref(null)
const uploadFileList = ref([])
const uploadCategory = ref('PRODUCT')

const MAX_FILE_SIZE = 100 * 1024 * 1024

const searchForm = reactive({
  fileName: '',
  category: ''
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

function getCategoryLabel(cat) {
  const map = { PRODUCT: '金融产品', REGULATION: '监管制度', LENDING: '助贷业务' }
  return map[cat] || cat || '-'
}

function getCategoryTagType(cat) {
  const map = { PRODUCT: '', REGULATION: 'warning', LENDING: 'success' }
  return map[cat] || 'info'
}

function getUploadStatusType(status) {
  const map = { pending: 'info', uploading: 'warning', success: 'success', error: 'danger' }
  return map[status] || 'info'
}

function getUploadStatusText(status) {
  const map = { pending: '待上传', uploading: '上传中', success: '已完成', error: '失败' }
  return map[status] || '待上传'
}

function validateFile(file) {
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
    if (searchForm.category) body.category = searchForm.category
    const res = await financeKnowledgePage(body)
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
  searchForm.category = ''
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
    const formData = new FormData()
    pendingFiles.forEach((f) => {
      formData.append('uploadFiles', f.raw)
    })
    const res = await financeUploadFiles(formData, uploadCategory.value)
    const successCount = res.data?.length || pendingFiles.length
    pendingFiles.forEach((f) => (f.status = 'success'))
    ElMessage.success(`上传成功：${successCount} 个文件（分类：${getCategoryLabel(uploadCategory.value)}）`)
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
      `确定要删除选中的 ${selectedIds.value.length} 个金融文档吗？此操作不可恢复。`,
      '提示',
      { type: 'warning' }
    )
    await financeKnowledgeDelete(selectedIds.value)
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
    await financeKnowledgeDelete([row.id])
    ElMessage.success('删除成功')
    loadData()
  } catch (e) {
  }
}

onMounted(() => {
  loadData()
})
</script>

<style scoped>
.finance-knowledge-container {
  padding: 4px;
}

.header-card {
  margin-bottom: 16px;
  border-radius: 10px;
}

.header-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.page-title {
  font-size: 18px;
  font-weight: 600;
  color: #303133;
  margin: 0;
}

.collection-tag {
  font-size: 12px;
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

.upload-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}

.upload-title {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
}

.upload-config {
  display: flex;
  align-items: center;
  gap: 8px;
}

.config-label {
  font-size: 13px;
  color: #606266;
  font-weight: 500;
}

.upload-dragger {
  width: 100%;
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

:deep(.el-card__body) {
  padding: 18px 20px;
}
</style>
