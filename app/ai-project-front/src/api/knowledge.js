import request from '@/utils/request'

export function uploadFiles(files, fileType = '01') {
  const formData = new FormData()
  files.forEach((file) => {
    formData.append('uploadFiles', file)
  })
  formData.append('fileType', fileType)
  return request({
    url: '/v1/knowledge/uploadFiles',
    method: 'post',
    data: formData,
    timeout: 300000
  })
}

export function getKnowledgeList(data) {
  return request({
    url: '/v1/knowledge/pageQuery',
    method: 'post',
    data
  })
}

export function deleteKnowledge(ids) {
  return request({
    url: '/v1/knowledge/delete',
    method: 'post',
    params: { ids }
  })
}

export function downloadKnowledge(ids) {
  return request({
    url: '/v1/knowledge/download',
    method: 'post',
    params: { ids }
  })
}
