import request from '@/utils/request'

const financeBase = '/finance/v1'

/* ======== 资金计划管理 ======== */

// 分页查询资金计划
export function getFundPlanPage(data) {
  return request({
    baseURL: '',
    url: `${financeBase}/fundPlan/page`,
    method: 'post',
    data
  })
}

// 新增资金计划
export function addFundPlan(data) {
  return request({
    baseURL: '',
    url: `${financeBase}/fundPlan/add`,
    method: 'post',
    data
  })
}

// 更新资金计划
export function updateFundPlan(data) {
  return request({
    baseURL: '',
    url: `${financeBase}/fundPlan/update`,
    method: 'post',
    data
  })
}

// 批量删除资金计划
export function deleteFundPlan(ids) {
  return request({
    baseURL: '',
    url: `${financeBase}/fundPlan/delete`,
    method: 'post',
    params: { ids }
  })
}

// 资金计划详情
export function getFundPlanDetail(id) {
  return request({
    baseURL: '',
    url: `${financeBase}/fundPlan/detail`,
    method: 'post',
    params: { id }
  })
}
