<template>
  <div class="sensitive-words-container">
    <!-- 查询条件 -->
    <el-card class="filter-card">
      <el-form :model="searchForm" inline class="search-form">
        <el-form-item label="敏感词">
          <el-input
            v-model="searchForm.word"
            placeholder="请输入敏感词"
            clearable
            style="width: 200px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="敏感词分类">
          <el-select
            v-model="searchForm.type"
            placeholder="请选择分类"
            clearable
            style="width: 200px"
          >
            <el-option
              v-for="item in typeList"
              :key="item.id"
              :label="item.typeName"
              :value="item.typeCode"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 敏感词列表 -->
    <el-card class="table-card">
      <div class="table-header">
        <h3 class="table-title">敏感词列表</h3>
        <div class="table-actions">
          <el-button type="primary" :icon="Plus" @click="handleAdd">新增敏感词</el-button>
          <el-button :icon="Setting" @click="typeDialogVisible = true">分类管理</el-button>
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
        <el-table-column prop="word" label="敏感词" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="word-text">{{ row.word }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="type" label="分类" width="140" align="center">
          <template #default="{ row }">
            <el-tag size="small">{{ getTypeName(row.type) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === '1' ? 'success' : 'danger'" size="small">
              {{ row.status === '1' ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdUser" label="创建人" width="120" align="center" />
        <el-table-column prop="updatedUser" label="更新人" width="120" align="center" />
        <el-table-column prop="createdTime" label="创建时间" min-width="170">
          <template #default="{ row }">
            {{ formatTime(row.createdTime) }}
          </template>
        </el-table-column>
        <el-table-column prop="updatedTime" label="更新时间" min-width="170">
          <template #default="{ row }">
            {{ formatTime(row.updatedTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="handleEdit(row)">编辑</el-button>
            <el-button type="danger" link size="small" @click="handleDelete(row)">删除</el-button>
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

    <!-- 新增/编辑敏感词弹窗 -->
    <el-dialog
      v-model="formDialogVisible"
      :title="formMode === 'add' ? '新增敏感词' : '编辑敏感词'"
      width="480px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="formData" :rules="formRules" label-width="90px">
        <el-form-item label="敏感词" prop="word">
          <el-input v-model="formData.word" placeholder="请输入敏感词" />
        </el-form-item>
        <el-form-item label="分类" prop="type">
          <el-select v-model="formData.type" placeholder="请选择分类" style="width: 100%">
            <el-option
              v-for="item in typeList"
              :key="item.id"
              :label="item.typeName"
              :value="item.typeCode"
            />
          </el-select>
        </el-form-item>
        <el-form-item v-if="formMode === 'edit'" label="状态" prop="status">
          <el-radio-group v-model="formData.status">
            <el-radio value="1">启用</el-radio>
            <el-radio value="0">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">确定</el-button>
      </template>
    </el-dialog>

    <!-- 敏感词分类管理弹窗 -->
    <el-dialog
      v-model="typeDialogVisible"
      title="敏感词类型管理"
      width="680px"
      :close-on-click-modal="false"
    >
      <div class="type-dialog-header">
        <el-input
          v-model="newType.typeCode"
          placeholder="分类编码"
          style="width: 180px"
        />
        <el-input
          v-model="newType.typeName"
          placeholder="分类名称"
          style="width: 200px"
        />
        <el-button type="primary" :icon="Plus" @click="handleAddType">新增</el-button>
      </div>
      <el-table
        :data="typeList"
        border
        stripe
        v-loading="typeLoading"
        style="width: 100%; margin-top: 12px"
      >
        <el-table-column type="index" label="序号" width="60" align="center" />
        <el-table-column prop="typeCode" label="分类编码" min-width="150" />
        <el-table-column prop="typeName" label="分类名称" min-width="150" />
        <el-table-column prop="createdUser" label="创建人" width="120" align="center" />
        <el-table-column prop="createdTime" label="创建时间" min-width="160">
          <template #default="{ row }">
            {{ formatTime(row.createdTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="80" align="center">
          <template #default="{ row }">
            <el-button type="danger" link size="small" @click="handleDeleteType(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="typeDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Delete, Plus, Setting } from '@element-plus/icons-vue'
import {
  getSensitiveWordsPage,
  addSensitiveWord,
  deleteSensitiveWord,
  batchDeleteSensitiveWords,
  updateSensitiveWord,
  getAllSensitiveWordsType,
  addSensitiveWordsType,
  deleteSensitiveWordsType
} from '@/api/sensitiveWords'

const loading = ref(false)
const submitting = ref(false)
const typeLoading = ref(false)
const selectedIds = ref([])
const tableData = ref([])
const typeList = ref([])

const searchForm = reactive({
  word: '',
  type: ''
})

const pagination = reactive({
  pageNum: 1,
  pageSize: 10,
  total: 0
})

// 新增/编辑表单
const formDialogVisible = ref(false)
const formMode = ref('add')
const formRef = ref(null)
const formData = reactive({
  id: null,
  word: '',
  type: '',
  status: '1'
})
const formRules = {
  word: [{ required: true, message: '请输入敏感词', trigger: 'blur' }],
  type: [{ required: true, message: '请选择分类', trigger: 'change' }]
}

// 分类管理弹窗
const typeDialogVisible = ref(false)
const newType = reactive({
  typeCode: '',
  typeName: ''
})

function formatTime(time) {
  if (!time) return '-'
  const d = new Date(time)
  if (isNaN(d.getTime())) return time
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

function getTypeName(typeCode) {
  const found = typeList.value.find((t) => t.typeCode === typeCode)
  return found ? found.typeName : typeCode || '-'
}

async function loadTypeList() {
  typeLoading.value = true
  try {
    const res = await getAllSensitiveWordsType()
    typeList.value = Array.isArray(res) ? res : (res.data || [])
  } catch (e) {
  } finally {
    typeLoading.value = false
  }
}

async function loadData() {
  loading.value = true
  try {
    const body = {
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize
    }
    if (searchForm.word) body.word = searchForm.word
    if (searchForm.type) body.type = searchForm.type
    const res = await getSensitiveWordsPage(body)
    tableData.value = res.data?.data || []
    pagination.total = res.data?.total || 0
  } catch (e) {
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  pagination.pageNum = 1
  loadData()
}

function handleReset() {
  searchForm.word = ''
  searchForm.type = ''
  handleSearch()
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

function handleSelectionChange(rows) {
  selectedIds.value = rows.map((r) => r.id)
}

function handleAdd() {
  formMode.value = 'add'
  formData.id = null
  formData.word = ''
  formData.type = ''
  formData.status = '1'
  formDialogVisible.value = true
}

function handleEdit(row) {
  formMode.value = 'edit'
  formData.id = row.id
  formData.word = row.word
  formData.type = row.type
  formData.status = row.status
  formDialogVisible.value = true
}

async function handleSubmit() {
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    submitting.value = true
    try {
      if (formMode.value === 'add') {
        await addSensitiveWord({ word: formData.word, type: formData.type })
        ElMessage.success('新增成功')
      } else {
        await updateSensitiveWord({
          id: formData.id,
          word: formData.word,
          type: formData.type,
          status: formData.status
        })
        ElMessage.success('修改成功')
      }
      formDialogVisible.value = false
      loadData()
    } catch (e) {
    } finally {
      submitting.value = false
    }
  })
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定要删除敏感词「${row.word}」吗？`, '提示', { type: 'warning' })
    await deleteSensitiveWord(row.id)
    ElMessage.success('删除成功')
    loadData()
  } catch (e) {
  }
}

async function handleBatchDelete() {
  if (selectedIds.value.length === 0) return
  try {
    await ElMessageBox.confirm(
      `确定要删除选中的 ${selectedIds.value.length} 个敏感词吗？`,
      '提示',
      { type: 'warning' }
    )
    await batchDeleteSensitiveWords(selectedIds.value)
    ElMessage.success('删除成功')
    selectedIds.value = []
    loadData()
  } catch (e) {
  }
}

async function handleAddType() {
  if (!newType.typeCode || !newType.typeName) {
    ElMessage.warning('请填写分类编码和名称')
    return
  }
  try {
    await addSensitiveWordsType({
      typeCode: newType.typeCode,
      typeName: newType.typeName
    })
    ElMessage.success('新增分类成功')
    newType.typeCode = ''
    newType.typeName = ''
    loadTypeList()
  } catch (e) {
  }
}

async function handleDeleteType(row) {
  try {
    await ElMessageBox.confirm(`确定要删除分类「${row.typeName}」吗？`, '提示', { type: 'warning' })
    await deleteSensitiveWordsType(row.id)
    ElMessage.success('删除成功')
    loadTypeList()
  } catch (e) {
  }
}

onMounted(() => {
  loadTypeList()
  loadData()
})
</script>

<style scoped>
.sensitive-words-container {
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

.word-text {
  color: #303133;
  font-weight: 500;
}

.type-dialog-header {
  display: flex;
  gap: 10px;
  align-items: center;
}
</style>
