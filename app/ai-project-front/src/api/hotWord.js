import request from '@/utils/request'

export function getHotWordList() {
  return request({
    url: '/v1/hotWord/getList',
    method: 'get'
  })
}

export function cleanHotWord() {
  return request({
    url: '/v1/hotWord/clean',
    method: 'get'
  })
}
