<template>
  <div class="log-list-container">
    <el-card class="filter-card">
      <el-form :model="searchForm" inline class="search-form">
        <el-form-item label="类名">
          <el-input
            v-model="searchForm.className"
            placeholder="请输入类名"
            clearable
            style="width: 180px"
          />
        </el-form-item>
        <el-form-item label="方法名">
          <el-input
            v-model="searchForm.methodName"
            placeholder="请输入方法名"
            clearable
            style="width: 180px"
          />
        </el-form-item>
        <el-form-item label="操作类型">
          <el-select
            v-model="searchForm.operateType"
            placeholder="全部类型"
            clearable
            style="width: 160px"
          >
            <el-option label="编辑类" value="EDIT" />
            <el-option label="模型访问类" value="MODEL" />
          </el-select>
        </el-form-item>
        <el-form-item label="请求参数">
          <el-input
            v-model="searchForm.requestParams"
            placeholder="请输入请求参数关键字"
            clearable
            style="width: 200px"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card class="table-card">
      <div class="table-header">
        <h3 class="table-title">操作日志列表</h3>
        <el-button
          type="danger"
          :icon="Delete"
          :disabled="selectedIds.length === 0"
          @click="handleBatchDelete"
        >
          批量删除
        </el-button>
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
        <el-table-column prop="className" label="类名" min-width="160" show-overflow-tooltip />
        <el-table-column prop="methodName" label="方法名" min-width="140" show-overflow-tooltip />
        <el-table-column prop="operateType" label="操作类型" width="120" align="center">
          <template #default="{ row }">
            <el-tag
              :type="row.operateType === 'MODEL' ? 'primary' : 'warning'"
              size="small"
              effect="light"
            >
              {{ typeLabel(row.operateType) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="costMs" label="耗时" width="90" align="center">
          <template #default="{ row }">
            {{ row.costMs != null ? row.costMs + ' ms' : '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="requestParams" label="请求参数" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="cell-pre">{{ row.requestParams ? formatJson(row.requestParams) : '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="response" label="响应结果" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="cell-pre">{{ row.response ? formatJson(row.response) : '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="operateUser" label="操作人" min-width="100" />
        <el-table-column prop="requestTime" label="请求时间" min-width="170">
          <template #default="{ row }">
            {{ formatTime(row.requestTime) }}
          </template>
        </el-table-column>
        <el-table-column prop="operateTime" label="操作日期" min-width="120" />
        <el-table-column label="操作" width="100" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="openDetailDialog(row)">
              详情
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

    <el-dialog
      v-model="detailVisible"
      title="日志详情"
      width="680px"
      :close-on-click-modal="false"
    >
      <el-descriptions :column="1" border v-if="currentLog" class="detail-desc">
        <el-descriptions-item label="日志 ID">
          {{ currentLog.id }}
        </el-descriptions-item>
        <el-descriptions-item label="类名">
          <code>{{ currentLog.className }}</code>
        </el-descriptions-item>
        <el-descriptions-item label="方法名">
          <code>{{ currentLog.methodName }}</code>
        </el-descriptions-item>
        <el-descriptions-item label="操作类型">
          {{ typeLabel(currentLog.operateType) }}
        </el-descriptions-item>
        <el-descriptions-item label="耗时">
          {{ currentLog.costMs != null ? currentLog.costMs + ' ms' : '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="操作人">
          {{ currentLog.operateUser }}
        </el-descriptions-item>
        <el-descriptions-item label="请求时间">
          {{ formatTime(currentLog.requestTime) }}
        </el-descriptions-item>
        <el-descriptions-item label="操作日期">
          {{ currentLog.operateTime }}
        </el-descriptions-item>
        <el-descriptions-item label="请求参数">
          <pre class="json-pre">{{ formatJson(currentLog.requestParams) }}</pre>
        </el-descriptions-item>
        <el-descriptions-item label="响应结果">
          <pre class="json-pre">{{ formatJson(currentLog.response) }}</pre>
        </el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button type="danger" @click="handleDelete(currentLog)" :disabled="!currentLog">
          删除此日志
        </el-button>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Delete } from '@element-plus/icons-vue'
import { getOperateLogList, batchDeleteOperateLog } from '@/api/operateLog'

const loading = ref(false)
const detailVisible = ref(false)
const currentLog = ref(null)
const selectedIds = ref([])

const searchForm = reactive({
  className: '',
  methodName: '',
  operateType: '',
  requestParams: ''
})

const OPERATE_TYPE_LABELS = {
  EDIT: '编辑类',
  MODEL: '模型访问类',
  QUERY: '查询类'
}

function typeLabel(type) {
  return OPERATE_TYPE_LABELS[type] || '-'
}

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

function formatJson(str) {
  if (!str) return '-'
  try {
    const obj = JSON.parse(str)
    return JSON.stringify(obj, null, 2)
  } catch {
    return str
  }
}

async function loadData() {
  loading.value = true
  try {
    const body = {
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize
    }
    if (searchForm.className) body.className = searchForm.className
    if (searchForm.methodName) body.methodName = searchForm.methodName
    if (searchForm.operateType) body.operateType = searchForm.operateType
    if (searchForm.requestParams) body.requestParams = searchForm.requestParams
    const res = await getOperateLogList(body)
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
  searchForm.className = ''
  searchForm.methodName = ''
  searchForm.operateType = ''
  searchForm.requestParams = ''
  handleSearch()
}

function handleSelectionChange(rows) {
  selectedIds.value = rows.map((r) => r.id)
}

function openDetailDialog(row) {
  currentLog.value = row
  detailVisible.value = true
}

async function handleBatchDelete() {
  try {
    await ElMessageBox.confirm(
      `确定要删除选中的 ${selectedIds.value.length} 条日志吗？此操作不可恢复。`,
      '提示',
      { type: 'warning' }
    )
    await batchDeleteOperateLog(selectedIds.value)
    ElMessage.success('删除成功')
    selectedIds.value = []
    loadData()
  } catch (e) {
  }
}

async function handleDelete(row) {
  if (!row) return
  try {
    await ElMessageBox.confirm('确定要删除此条日志吗？', '提示', { type: 'warning' })
    await batchDeleteOperateLog([row.id])
    ElMessage.success('删除成功')
    detailVisible.value = false
    loadData()
  } catch (e) {
  }
}

onMounted(() => {
  loadData()
})
</script>

<style scoped>
.log-list-container {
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

.detail-desc {
  margin-bottom: 16px;
}

.json-pre {
  margin: 0;
  padding: 12px;
  background: #f5f7fa;
  border-radius: 6px;
  font-size: 12px;
  font-family: 'Menlo', 'Monaco', 'Courier New', monospace;
  white-space: pre-wrap;
  word-break: break-all;
  max-height: 200px;
  overflow-y: auto;
  color: #303133;
  line-height: 1.6;
}
</style>
