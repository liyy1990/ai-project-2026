import request from '@/utils/request'

export function login(data) {
  return request({
    url: '/v1/user/login',
    method: 'post',
    params: data
  })
}

export function register(data) {
  return request({
    url: '/v1/user/register',
    method: 'post',
    data
  })
}

export function logout() {
  return request({
    url: '/v1/user/logout',
    method: 'post'
  })
}

export function updatePassword(data) {
  return request({
    url: '/v1/user/updatePassword',
    method: 'post',
    data
  })
}

export function getUserList(data) {
  return request({
    url: '/v1/user/pageList',
    method: 'post',
    data
  })
}

export function addUser(data) {
  return request({
    url: '/v1/user/addUser',
    method: 'post',
    data
  })
}

export function updateUser(data) {
  return request({
    url: '/v1/user/updateUser',
    method: 'post',
    data
  })
}

export function updateStatus(status, id) {
  return request({
    url: '/v1/user/updateStatus',
    method: 'post',
    params: { status, id }
  })
}

export function resetPassword(id) {
  return request({
    url: '/v1/user/resetPassword',
    method: 'post',
    params: { id }
  })
}
