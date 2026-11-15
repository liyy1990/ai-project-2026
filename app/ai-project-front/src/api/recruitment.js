import request, { authHeaders } from '@/utils/request'

const recruitBase = '/agent/v1/recruitment'

/**
 * 查询可选的简历文件列表（知识库中 file_type=02 的简历文件）
 * @returns {Promise<any>} [{ id, fileName, version, createTime }]
 */
export function getResumeFiles() {
  return request({
    baseURL: '',
    url: `${recruitBase}/resumeFiles`,
    method: 'get',
    timeout: 30000
  })
}

/**
 * 启动招聘流程
 * @param {Object} data
 * @param {string} [data.resumeFileId] 简历文件ID（从向量库读取，推荐）
 * @param {string} [data.resumeFileName] 简历文件名
 * @param {string} [data.resumeText] 简历文本（未选择简历文件时使用）
 * @param {string} data.targetPosition 目标岗位
 * @param {string} [data.candidateName] 候选人姓名
 * @returns {Promise<any>} { status, threadId, node?, score_summary?, score_grade? }
 */
export function startRecruitment(data) {
  return request({
    baseURL: '',
    url: `${recruitBase}/start`,
    method: 'post',
    data,
    timeout: 180000
  })
}

/**
 * 启动招聘流程（SSE 流式）
 *
 * <p>后端 /start 返回 text/event-stream，逐节点推送执行过程（思考过程），
 * 遇到 HITL 节点推送 interruption 事件，流程结束推送 complete 事件。</p>
 *
 * @param {Object} data 同 startRecruitment
 * @param {Object} callbacks
 * @param {(event: any) => void} callbacks.onNode 每个节点完成时回调（含普通节点 & 中断节点）
 * @param {(event: any) => void} callbacks.onComplete 流程完成回调
 * @param {(event: any) => void} callbacks.onError 流程执行异常回调
 * @returns {Promise<void>}
 */
export async function startRecruitmentStream(data, callbacks = {}) {
  const { onNode, onComplete, onError } = callbacks
  const response = await fetch(`${recruitBase}/start`, {
    method: 'POST',
    headers: authHeaders({ 'Content-Type': 'application/json', Accept: 'text/event-stream' }),
    body: JSON.stringify(data)
  })
  if (!response.ok) {
    const err = new Error(`HTTP ${response.status}`)
    onError && onError({ message: err.message })
    throw err
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''

  while (true) {
    const { done, value } = await reader.read()
    if (done) break

    buffer += decoder.decode(value, { stream: true })
    // SSE 事件以空行分隔，逐条解析
    const chunks = buffer.split('\n\n')
    buffer = chunks.pop() || ''

    for (const chunk of chunks) {
      const dataLine = chunk
        .split('\n')
        .find((l) => l.startsWith('data:'))
      if (!dataLine) continue
      const payload = dataLine.slice(5).trim()
      if (!payload || payload === '[DONE]') continue

      let parsed
      try {
        parsed = JSON.parse(payload)
      } catch {
        continue
      }

      const type = parsed.type
      if (type === 'complete') {
        onComplete && onComplete(parsed)
      } else if (type === 'error') {
        onError && onError(parsed)
      } else {
        onNode && onNode(parsed)
      }
    }
  }

  // 处理 buffer 中残留的最后一条
  if (buffer.trim()) {
    const dataLine = buffer.split('\n').find((l) => l.startsWith('data:'))
    if (dataLine) {
      const payload = dataLine.slice(5).trim()
      if (payload && payload !== '[DONE]') {
        try {
          const parsed = JSON.parse(payload)
          const type = parsed.type
          if (type === 'complete') onComplete && onComplete(parsed)
          else if (type === 'error') onError && onError(parsed)
          else onNode && onNode(parsed)
        } catch { /* ignore */ }
      }
    }
  }
}

/**
 * HR确认评分
 * @param {Object} data
 * @param {string} data.threadId 会话线程ID
 * @param {string} data.approveResult 审批结果：pass|reject|skip
 * @param {string} data.approvalOpinion 审批意见
 * @returns {Promise<any>} { status, threadId, node?, interview_questions? }
 */
export function approveScore(data) {
  return request({
    baseURL: '',
    url: `${recruitBase}/approveScore`,
    method: 'post',
    data,
    timeout: 180000
  })
}

/**
 * 候选人提交笔试答案
 * @param {Object} data
 * @param {string} data.threadId 会话线程ID
 * @param {string} data.answers 答案文本
 * @returns {Promise<any>} { status, threadId, node?, offer_content? }
 */
export function submitAnswer(data) {
  return request({
    baseURL: '',
    url: `${recruitBase}/submitAnswer`,
    method: 'post',
    data,
    timeout: 300000
  })
}

/**
 * HR审批Offer
 * @param {Object} data
 * @param {string} data.threadId 会话线程ID
 * @param {string} data.offerText Offer文本内容（可修改后的）
 * @returns {Promise<any>} { status, threadId, final_decision, content }
 */
export function approveOffer(data) {
  return request({
    baseURL: '',
    url: `${recruitBase}/approveOffer`,
    method: 'post',
    data,
    timeout: 120000
  })
}

/**
 * HR拒绝（评分/面试/背调/Offer）
 * @param {Object} data
 * @param {string} data.threadId 会话线程ID
 * @param {string} data.approvalOpinion 拒绝原因
 * @param {string} data.stage 当前节点名（如 score_approval_node）
 * @returns {Promise<any>} { status, threadId, stage, approval_opinion, message }
 */
export function rejectRecruitment(data) {
  return request({
    baseURL: '',
    url: `${recruitBase}/reject`,
    method: 'post',
    data,
    timeout: 120000
  })
}

/**
 * 查询流程状态
 * @param {string} threadId 会话线程ID
 * @returns {Promise<any>} { status, threadId, node?, reason? }
 */
export function getRecruitmentStatus(threadId) {
  return request({
    baseURL: '',
    url: `${recruitBase}/status`,
    method: 'post',
    params: { threadId },
    timeout: 30000
  })
}

/**
 * 一面（人工）提交
 * @param {Object} data
 * @param {string} data.threadId 会话线程ID
 * @param {string} data.approveResult 审批结果：pass|reject
 * @param {string} data.approvalOpinion 一面审批意见
 * @returns {Promise<any>} { status, threadId, node?, second_prefill? }
 */
export function firstInterview(data) {
  return request({
    baseURL: '',
    url: `${recruitBase}/firstInterview`,
    method: 'post',
    data,
    timeout: 180000
  })
}

/**
 * 二面（人工）提交
 * @param {Object} data
 * @param {string} data.threadId 会话线程ID
 * @param {string} data.approveResult 审批结果：pass|reject
 * @param {string} data.approvalOpinion 二面审批意见
 * @returns {Promise<any>} { status, threadId, node?, hr_prefill? }
 */
export function secondInterview(data) {
  return request({
    baseURL: '',
    url: `${recruitBase}/secondInterview`,
    method: 'post',
    data,
    timeout: 180000
  })
}

/**
 * HR面（人工）提交
 * @param {Object} data
 * @param {string} data.threadId 会话线程ID
 * @param {string} data.approveResult 审批结果：pass|reject
 * @param {string} data.approvalOpinion HR面审批意见
 * @returns {Promise<any>} { status, threadId, node?, bg_prefill? }
 */
export function hrInterview(data) {
  return request({
    baseURL: '',
    url: `${recruitBase}/hrInterview`,
    method: 'post',
    data,
    timeout: 180000
  })
}

/**
 * 背调决策（人工）提交
 * @param {Object} data
 * @param {string} data.threadId 会话线程ID
 * @param {string} data.approveResult 审批结果：pass|reject
 * @param {string} data.approvalOpinion 背调审批意见
 * @returns {Promise<any>} { status, threadId, node?, offer_content? }
 */
export function backgroundDecision(data) {
  return request({
    baseURL: '',
    url: `${recruitBase}/backgroundDecision`,
    method: 'post',
    data,
    timeout: 180000
  })
}

/**
 * 时间旅行：查询完整 checkpoint 历史快照列表
 * @param {string} threadId 会话线程ID
 * @returns {Promise<{
 *   threadId, snapshotCount, candidateName, targetPosition, latestNode, latestNext,
 *   snapshots: Array<{index, node, next, checkpointId, state}>
 * }>}
 */
export function getCheckpointHistory(threadId) {
  return request({
    baseURL: '',
    url: `${recruitBase}/checkpoint/history`,
    method: 'get',
    params: { threadId },
    timeout: 30000
  })
}

/**
 * 时间旅行：从指定 checkpointId 恢复并重放后续节点（不重跑前置AI节点，0秒跳转）
 * @param {Object} data
 * @param {string} data.threadId 原线程ID
 * @param {string} data.checkPointId 目标快照ID（来自/getCheckpointHistory返回值）
 * @returns {Promise<{threadId, status, node, replayMode, originalThreadId, forkedFromCheckpoint}>}
 *          返回新 replayThreadId + 中断信息（原线程历史不被修改）
 */
export function replayFromCheckpoint(data) {
  return request({
    baseURL: '',
    url: `${recruitBase}/checkpoint/replay`,
    method: 'post',
    data,
    timeout: 120000
  })
}

