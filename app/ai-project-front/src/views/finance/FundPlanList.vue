<template>
  <div class="fund-plan-container">
    <!-- 查询条件 -->
    <el-card class="filter-card">
      <el-form :model="searchForm" inline class="search-form">
        <el-form-item label="计划编号">
          <el-input
            v-model="searchForm.planNo"
            placeholder="请输入计划编号"
            clearable
            style="width: 200px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="计划名称">
          <el-input
            v-model="searchForm.planName"
            placeholder="请输入计划名称"
            clearable
            style="width: 200px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select
            v-model="searchForm.status"
            placeholder="请选择状态"
            clearable
            style="width: 160px"
          >
            <el-option label="待审批" :value="1" />
            <el-option label="已生效" :value="2" />
            <el-option label="已关闭" :value="3" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 资金计划列表 -->
    <el-card class="table-card">
      <div class="table-header">
        <h3 class="table-title">资金计划列表</h3>
        <div class="table-actions">
          <el-button type="primary" :icon="Plus" @click="handleAdd">新增资金计划</el-button>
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
        <el-table-column prop="planNo" label="计划编号" min-width="140" show-overflow-tooltip />
        <el-table-column prop="planName" label="计划名称" min-width="180" show-overflow-tooltip />
        <el-table-column prop="startDate" label="开始日期" width="120" align="center" />
        <el-table-column prop="endDate" label="结束日期" width="120" align="center" />
        <el-table-column prop="totalAnount" label="计划总金额" min-width="140" align="right">
          <template #default="{ row }">
            {{ formatAmount(row.totalAnount) }}
          </template>
        </el-table-column>
        <el-table-column prop="departmentId" label="归属资金方" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="row.departmentId === 1 ? 'primary' : 'warning'" size="small">
              {{ departmentLabel(row.departmentId) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" size="small">
              {{ statusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" min-width="170">
          <template #default="{ row }">
            {{ formatTime(row.createdAt) }}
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

    <!-- 新增/编辑资金计划弹窗 -->
    <el-dialog
      v-model="formDialogVisible"
      :title="formMode === 'add' ? '新增资金计划' : '编辑资金计划'"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="formData" :rules="formRules" label-width="100px">
        <el-form-item label="计划编号" prop="planNo">
          <el-input v-model="formData.planNo" placeholder="请输入计划编号" />
        </el-form-item>
        <el-form-item label="计划名称" prop="planName">
          <el-input v-model="formData.planName" placeholder="请输入计划名称" />
        </el-form-item>
        <el-form-item label="开始日期" prop="startDate">
          <el-date-picker
            v-model="formData.startDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="请选择开始日期"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="结束日期" prop="endDate">
          <el-date-picker
            v-model="formData.endDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="请选择结束日期"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="计划总金额" prop="totalAnount">
          <el-input-number
            v-model="formData.totalAnount"
            :precision="2"
            :min="0"
            :controls="false"
            placeholder="请输入金额"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="归属资金方" prop="departmentId">
          <el-select v-model="formData.departmentId" placeholder="请选择归属资金方" style="width: 100%">
            <el-option label="资金" :value="1" />
            <el-option label="增信" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="formMode === 'edit'" label="状态" prop="status">
          <el-radio-group v-model="formData.status">
            <el-radio :value="1">待审批</el-radio>
            <el-radio :value="2">已生效</el-radio>
            <el-radio :value="3">已关闭</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Delete, Plus } from '@element-plus/icons-vue'
import {
  getFundPlanPage,
  addFundPlan,
  updateFundPlan,
  deleteFundPlan,
  getFundPlanDetail
} from '@/api/fundPlan'

const loading = ref(false)
const submitting = ref(false)
const selectedIds = ref([])
const tableData = ref([])

const searchForm = reactive({
  planNo: '',
  planName: '',
  status: null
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
  planNo: '',
  planName: '',
  startDate: '',
  endDate: '',
  totalAnount: null,
  departmentId: null,
  status: 1
})
const formRules = {
  planNo: [{ required: true, message: '请输入计划编号', trigger: 'blur' }],
  planName: [{ required: true, message: '请输入计划名称', trigger: 'blur' }],
  startDate: [{ required: true, message: '请选择开始日期', trigger: 'change' }],
  endDate: [{ required: true, message: '请选择结束日期', trigger: 'change' }],
  totalAnount: [{ required: true, message: '请输入计划总金额', trigger: 'blur' }],
  departmentId: [{ required: true, message: '请选择归属资金方', trigger: 'change' }]
}

function formatTime(time) {
  if (!time) return '-'
  const d = new Date(time)
  if (isNaN(d.getTime())) return time
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

function formatAmount(amount) {
  if (amount === null || amount === undefined || amount === '') return '-'
  return Number(amount).toFixed(2)
}

function departmentLabel(departmentId) {
  if (departmentId === 1) return '资金'
  if (departmentId === 2) return '增信'
  return '-'
}

function statusLabel(status) {
  if (status === 1) return '待审批'
  if (status === 2) return '已生效'
  if (status === 3) return '已关闭'
  return '-'
}

function statusTagType(status) {
  if (status === 2) return 'success'
  if (status === 3) return 'info'
  return 'warning'
}

async function loadData() {
  loading.value = true
  try {
    const body = {
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize
    }
    if (searchForm.planNo) body.planNo = searchForm.planNo
    if (searchForm.planName) body.planName = searchForm.planName
    if (searchForm.status !== null && searchForm.status !== '') body.status = searchForm.status
    const res = await getFundPlanPage(body)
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
  searchForm.planNo = ''
  searchForm.planName = ''
  searchForm.status = null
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

function resetForm() {
  formData.id = null
  formData.planNo = ''
  formData.planName = ''
  formData.startDate = ''
  formData.endDate = ''
  formData.totalAnount = null
  formData.departmentId = null
  formData.status = 1
}

function handleAdd() {
  formMode.value = 'add'
  resetForm()
  formDialogVisible.value = true
}

async function handleEdit(row) {
  formMode.value = 'edit'
  resetForm()
  try {
    const res = await getFundPlanDetail(row.id)
    const detail = res.data || row
    formData.id = detail.id
    formData.planNo = detail.planNo
    formData.planName = detail.planName
    formData.startDate = detail.startDate
    formData.endDate = detail.endDate
    formData.totalAnount = detail.totalAnount === null || detail.totalAnount === undefined ? null : Number(detail.totalAnount)
    formData.departmentId = detail.departmentId === null || detail.departmentId === undefined ? null : Number(detail.departmentId)
    formData.status = detail.status
    formDialogVisible.value = true
  } catch (e) {
  }
}

async function handleSubmit() {
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    submitting.value = true
    try {
      if (formMode.value === 'add') {
        await addFundPlan({
          planNo: formData.planNo,
          planName: formData.planName,
          startDate: formData.startDate,
          endDate: formData.endDate,
          totalAnount: formData.totalAnount,
          departmentId: formData.departmentId
        })
        ElMessage.success('新增成功')
      } else {
        await updateFundPlan({
          id: formData.id,
          planNo: formData.planNo,
          planName: formData.planName,
          startDate: formData.startDate,
          endDate: formData.endDate,
          totalAnount: formData.totalAnount,
          departmentId: formData.departmentId,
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
    await ElMessageBox.confirm(`确定要删除资金计划「${row.planName}」吗？`, '提示', { type: 'warning' })
    await deleteFundPlan([row.id])
    ElMessage.success('删除成功')
    loadData()
  } catch (e) {
  }
}

async function handleBatchDelete() {
  if (selectedIds.value.length === 0) return
  try {
    await ElMessageBox.confirm(
      `确定要删除选中的 ${selectedIds.value.length} 个资金计划吗？`,
      '提示',
      { type: 'warning' }
    )
    await deleteFundPlan(selectedIds.value)
    ElMessage.success('删除成功')
    selectedIds.value = []
    loadData()
  } catch (e) {
  }
}

onMounted(() => {
  loadData()
})
</script>

<style scoped>
.fund-plan-container {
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
</style>
