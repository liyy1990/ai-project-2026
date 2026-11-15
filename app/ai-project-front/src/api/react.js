import request, { authHeaders } from '@/utils/request'

const reactBase = '/finance/v1/react'

/**
 * 启动小贷智能审批 ReAct 任务（SSE）
 * @param {Object} data 借款申请参数
 * @param {string} data.name 申请人姓名
 * @param {string} data.idCard 身份证号
 * @param {string} data.mobile 手机号
 * @param {number} data.requestedAmount 申请金额（元）
 * @param {number} [data.termMonths=12] 借款期限（月）
 * @param {string} [data.applicantType="个人"] 申请主体类型
 * @param {string} [data.licenseNo] 企业营业执照号
 */
export function startLoanApproval(data) {
  return fetch('/finance/v1/react/loan/start', {
    method: 'POST',
    headers: authHeaders({ 'Content-Type': 'application/json' }),
    body: JSON.stringify(data)
  })
}

/**
 * 恢复 HITL 审批
 * @param {Object} data
 * @param {string} data.runId
 * @param {boolean} data.approved true=通过 false=拒绝
 */
export function resumeHitl(data) {
  return request({
    baseURL: '',
    url: `${reactBase}/loan/hitl/resume`,
    method: 'post',
    data,
    timeout: 120000
  })
}

/** 查询运行中任务状态 */
export function getRun(runId) {
  return request({
    baseURL: '',
    url: `${reactBase}/run/${runId}`,
    method: 'get',
    timeout: 10000
  })
}

/** 列出所有运行中任务 */
export function listRuns() {
  return request({
    baseURL: '',
    url: `${reactBase}/runs`,
    method: 'get',
    timeout: 10000
  })
}

/** Checkpoint 列表查询（断点续跑） */
export function listCheckpoints(runId) {
  return request({
    baseURL: '',
    url: `${reactBase}/checkpoints/${runId}`,
    method: 'get',
    timeout: 10000
  })
}

/** 工具审计日志查询 */
export function listAuditLogs(params) {
  return request({
    baseURL: '',
    url: `${reactBase}/audit/logs`,
    method: 'get',
    params,
    timeout: 15000
  })
}

/** ReAct 指标汇总 */
export function getMetrics() {
  return request({
    baseURL: '',
    url: `${reactBase}/observability/metrics`,
    method: 'get',
    timeout: 10000
  })
}
