import request from '@/utils/request'
import { useUserStore } from '@/stores/user'

/**
 * RAG会话 - 流式请求
 * @param {Object} param0
 * @param {string} param0.message 用户问题
 * @param {string} param0.topic 主题
 * @param {string[]} param0.sources 数据源文件名列表
 * @returns {Promise<Response>} fetch Response对象，用于读取流
 */
export function ragSession({ message, topic, sources }) {
  const params = new URLSearchParams()
  params.append('message', message)
  if (topic) params.append('topic', topic)
  if (sources && sources.length > 0) {
    sources.forEach(s => params.append('sources', s))
  }

  const userStore = useUserStore()
  const headers = {
    'Accept': 'text/event-stream'
  }
  if (userStore.token) {
    headers['authorization'] = 'Bearer ' + userStore.token
  }

  return fetch('/api/v1/aiRag/ragSession', {
    method: 'POST',
    headers,
    body: params
  })
}

/**
 * 获取RAG会话主题列表
 * @returns {Promise<string[]>} conversationId列表
 */
export function getRagTopics() {
  return request({
    url: '/v1/aiRag/ragTopics',
    method: 'post'
  })
}

/**
 * 获取指定会话的历史消息
 * @param {string} conversationId 会话ID
 * @returns {Promise} 历史消息列表
 */
export function getChatHistory(conversationId) {
  return request({
    url: '/v1/aiRag/getChatHistory',
    method: 'post',
    params: { conversationId }
  })
}

/**
 * 删除RAG会话主题
 * @param {string} topic 完整topic（fullTopic = 显示部分 + 分隔符 + uuid）
 * @returns {Promise}
 */
export function delRagTopic(topic) {
  return request({
    url: '/v1/aiRag/delRagTopic',
    method: 'post',
    params: { topic }
  })
}
