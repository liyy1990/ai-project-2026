import request from '@/utils/request'

/* ======== 敏感词管理 ======== */

// 分页查询敏感词
export function getSensitiveWordsPage(data) {
  return request({
    url: '/v1/sensitiveWords/pageQuery',
    method: 'post',
    data
  })
}

// 新增敏感词
export function addSensitiveWord(data) {
  return request({
    url: '/v1/sensitiveWords/addSensitiveWord',
    method: 'post',
    data
  })
}

// 删除敏感词（单个）
export function deleteSensitiveWord(id) {
  return request({
    url: '/v1/sensitiveWords/deleteSensitiveWord',
    method: 'post',
    params: { id }
  })
}

// 批量删除敏感词
export function batchDeleteSensitiveWords(ids) {
  return request({
    url: '/v1/sensitiveWords/batchDeleteSensitiveWords',
    method: 'post',
    params: { ids }
  })
}

// 更新敏感词
export function updateSensitiveWord(data) {
  return request({
    url: '/v1/sensitiveWords/updateSensitiveWord',
    method: 'post',
    data
  })
}

/* ======== 敏感词分类 ======== */

// 查询所有敏感词分类
export function getAllSensitiveWordsType() {
  return request({
    url: '/v1/sensitiveWords/getAllType',
    method: 'get'
  })
}

// 新增敏感词分类
export function addSensitiveWordsType(data) {
  return request({
    url: '/v1/sensitiveWords/addType',
    method: 'post',
    data
  })
}

// 删除敏感词分类
export function deleteSensitiveWordsType(id) {
  return request({
    url: '/v1/sensitiveWords/deleteType',
    method: 'post',
    params: { id }
  })
}
