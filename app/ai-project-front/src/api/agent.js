import request from '@/utils/request'

// 覆盖 baseURL，避免 axios 默认的 /api 前缀导致请求路径变为 /api/agent/v1/...
const agentBase = '/agent/v1'

/**
 * Agent 聊天（带天气工具的智能体 get_weather）
 * @param {Object} data
 * @param {string} data.userQuestion 用户问题
 * @param {string} data.threadId 会话线程ID（用于上下文管理）
 * @returns {Promise<any>}
 */
export function agentChat(data) {
  const body = new URLSearchParams()
  if (data.userQuestion !== undefined) body.append('userQuestion', data.userQuestion)
  if (data.threadId !== undefined) body.append('threadId', data.threadId)
  return request({
    baseURL: '',
    url: `${agentBase}/agentChat/chat`,
    method: 'post',
    data: body,
    timeout: 120000
  })
}

/**
 * Text-to-SQL 助手
 * @param {Object} data
 * @param {string} data.message 用户问题（自然语言）
 * @param {string} [data.sessionId] 会话ID（为空时后端自动生成）
 * @returns {Promise<any>}
 */
export function textToSql(data) {
  return request({
    baseURL: '',
    url: `${agentBase}/sqlAgent/textToSql`,
    method: 'post',
    data,
    timeout: 120000
  })
}

/**
 * 获取 Agent 助手工具列表（从后端 AgentAssistantController 接口）
 * @returns {Promise<any>} 返回 { code, data: [{ typeCode, typeName }...], message }
 */
export function getAgentTools() {
  return request({
    baseURL: '',
    url: `${agentBase}/agentAssistant/agentTools`,
    method: 'get',
    timeout: 30000
  })
}
