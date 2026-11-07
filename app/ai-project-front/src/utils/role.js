/**
 * 用户角色常量：admin 管理员 / Official 正式用户 / casual 临时用户
 */
export const ROLE_OPTIONS = [
  { value: 'admin', label: '管理员', tagType: 'danger' },
  { value: 'Official', label: '正式用户', tagType: 'success' },
  { value: 'casual', label: '临时用户', tagType: 'info' }
]

export function roleLabel(code) {
  return ROLE_OPTIONS.find((item) => item.value === code)?.label || '临时用户'
}

export function roleTagType(code) {
  return ROLE_OPTIONS.find((item) => item.value === code)?.tagType || 'info'
}
