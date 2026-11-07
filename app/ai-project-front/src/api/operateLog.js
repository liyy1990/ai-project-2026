import request from '@/utils/request'

export function getOperateLogList(data) {
  return request({
    url: '/v1/operateLog/pageList',
    method: 'post',
    data
  })
}

export function batchDeleteOperateLog(ids) {
  return request({
    url: '/v1/operateLog/batchDelete',
    method: 'post',
    params: { ids }
  })
}
