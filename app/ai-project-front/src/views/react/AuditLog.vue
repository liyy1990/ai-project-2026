<template>
  <div class="audit-log">
    <el-card shadow="hover">
      <template #header>
        <div class="card-header">
          <el-icon><Tickets /></el-icon>
          <span>工具审计日志</span>
        </div>
      </template>

      <el-alert type="warning" :closable="false" style="margin-bottom:16px">
        <template #title>
          <b>审计表尚未建立</b> —— 当前接口返回占位数据，待 <code>finance_react_audit_log</code> 表创建 + ReActEventBus 新增全局订阅者落库后生效。
        </template>
      </el-alert>

      <!-- 筛选条件 -->
      <el-form :inline="true" :model="filters" style="margin-bottom:16px">
        <el-form-item label="工具名">
          <el-input v-model="filters.toolName" placeholder="如 CreditReportTool" clearable />
        </el-form-item>
        <el-form-item label="Run ID">
          <el-input v-model="filters.runId" placeholder="运行ID" clearable />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="resetFilters">重置</el-button>
        </el-form-item>
      </el-form>

      <!-- 占位审计数据（Mock） -->
      <el-table :data="mockAuditLogs" stripe border>
        <el-table-column type="index" label="#" width="60" />
        <el-table-column prop="timestamp" label="时间" width="180" />
        <el-table-column prop="runId" label="Run ID" min-width="200">
          <template #default="{ row }">
            <code>{{ row.runId }}</code>
          </template>
        </el-table-column>
        <el-table-column prop="toolName" label="工具名" width="220">
          <template #default="{ row }">
            <el-tag :type="toolTagType(row.toolName)" size="small">{{ row.toolName }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="args" label="参数" min-width="200">
          <template #default="{ row }">
            <pre class="arg-pre">{{ row.args }}</pre>
          </template>
        </el-table-column>
        <el-table-column prop="result" label="结果（截断）" min-width="250">
          <template #default="{ row }">
            <pre class="arg-pre">{{ row.result }}</pre>
          </template>
        </el-table-column>
        <el-table-column prop="costMs" label="耗时(ms)" width="90" align="right" />
        <el-table-column prop="success" label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="row.success ? 'success' : 'danger'" size="small">{{ row.success ? '成功' : '失败' }}</el-tag>
          </template>
        </el-table-column>
      </el-table>

      <!-- 后端返回的占位信息 -->
      <div v-if="backendInfo" style="margin-top:16px;padding:12px;background:#f4f4f5;border-radius:4px">
        <h4 style="margin:0 0 8px">🔧 后端接口返回</h4>
        <pre class="arg-pre">{{ JSON.stringify(backendInfo, null, 2) }}</pre>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { Tickets } from '@element-plus/icons-vue'
import { listAuditLogs } from '@/api/react'

const filters = ref({ toolName: '', runId: '' })
const backendInfo = ref(null)

const mockAuditLogs = [
  { timestamp: '2025-01-15 14:32:01', runId: 'abc123def456', toolName: 'CreditReportTool', args: '{"idCard":"110101199001011234"}', result: '{"creditScore":720,"overdueTimes":0,"riskLevel":"低"}', costMs: 245, success: true },
  { timestamp: '2025-01-15 14:32:03', runId: 'abc123def456', toolName: 'AntiFraudScoreTool', args: '{"name":"张三","mobile":"13800138000"}', result: '{"fraudScore":8,"tags":["设备指纹异常"]}', costMs: 312, success: true },
  { timestamp: '2025-01-15 14:32:05', runId: 'abc123def456', toolName: 'BusinessInfoTool', args: '{"licenseNo":""}', result: '{"note":"个人申请，跳过企业查询"}', costMs: 5, success: true },
  { timestamp: '2025-01-15 14:32:08', runId: 'abc123def456', toolName: 'RiskRuleValidateTool', args: '{"amount":500000}', result: '{"hitRules":[],"maxAmount":2000000}', costMs: 18, success: true },
  { timestamp: '2025-01-15 14:32:11', runId: 'abc123def456', toolName: 'LoanApprovalDecisionTool', args: '{"amount":500000,"termMonths":12}', result: '{"needHitl":true,"reason":"额度>20万触发人工审批"}', costMs: 45, success: true }
]

function toolTagType(name) {
  if (name.includes('Credit')) return 'primary'
  if (name.includes('Fraud')) return 'warning'
  if (name.includes('Business')) return 'info'
  if (name.includes('Risk')) return 'danger'
  if (name.includes('LoanApproval')) return 'success'
  return ''
}

async function search() {
  try {
    const data = await listAuditLogs(filters.value)
    backendInfo.value = data
  } catch (e) { /* 占位接口无 code 包装 */ }
}

function resetFilters() {
  filters.value = { toolName: '', runId: '' }
}

onMounted(() => search())
</script>

<style scoped>
.card-header { display: flex; align-items: center; gap: 8px; font-weight: 600; }
.arg-pre { margin: 0; padding: 4px 6px; background: #f5f5f5; border-radius: 3px; font-size: 12px; white-space: pre-wrap; word-break: break-all; max-height: 80px; overflow-y: auto; }
</style>
