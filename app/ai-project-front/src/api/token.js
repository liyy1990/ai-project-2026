import request from '@/utils/request'

// 覆盖 baseURL，避免 axios 默认的 /api 前缀导致请求打到 ai-rag(8080)；
// 与后端 ApplicationConstant.API_VERSION 保持一致：/agent/v1/token/usage
const tokenBase = '/agent/v1/token/usage'

/** 当日实时累计（Redis Hash 平铺 map：{model}:prompt/:completion/:calls/:costMicros） */
export function getTodayUsage() {
  return request({ url: `${tokenBase}/today`, method: 'get', baseURL: '' })
}

/** 区间汇总（按场景+模型分组） */
export function getUsageSummary(start, end) {
  return request({ url: `${tokenBase}/summary`, method: 'get', params: { start, end }, baseURL: '' })
}

/** 调用明细分页 */
export function getUsageRecords(params) {
  return request({ url: `${tokenBase}/records`, method: 'get', params, baseURL: '' })
}
