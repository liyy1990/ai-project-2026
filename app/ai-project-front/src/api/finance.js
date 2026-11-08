import request from '@/utils/request'

const financeBase = '/finance/v1'

// === RAG 对话（SSE 流式，用原生 fetch 而不是 axios）===
export function financeRagStream({ message, conversationId }) {
  return fetch(`${financeBase}/rag/ragSession?message=${encodeURIComponent(message)}&conversationId=${encodeURIComponent(conversationId || 'default')}`, {
    method: 'POST',
    headers: {
      'Authorization': localStorage.getItem('token') || ''
    }
  })
}

// === Agent 对话 ===
export function financeAgentChat(data) {
  return request({
    baseURL: '',
    url: `${financeBase}/agent/chat`,
    method: 'post',
    data,
    timeout: 180000
  })
}

export function financeAgentApprove(data) {
  return request({
    baseURL: '',
    url: `${financeBase}/agent/hitl/approve`,
    method: 'post',
    data
  })
}
