<template>
  <div class="profile-container">
    <el-row :gutter="20">
      <el-col :span="8">
        <el-card class="profile-card">
          <div class="avatar-section">
            <el-avatar :size="80" :style="{ background: 'var(--primary-blue)' }">
              <el-icon :size="36"><UserFilled /></el-icon>
            </el-avatar>
            <h3 class="user-name">{{ userStore.userInfo?.name || '用户' }}</h3>
            <p class="user-role">{{ userStore.userInfo?.userName }}</p>
          </div>
          <el-divider />
          <div class="user-detail">
            <div class="detail-item">
              <span class="detail-label">用户 ID</span>
              <span class="detail-value">{{ userStore.userInfo?.id || '-' }}</span>
            </div>
            <div class="detail-item">
              <span class="detail-label">用户名</span>
              <span class="detail-value">{{ userStore.userInfo?.userName || '-' }}</span>
            </div>
            <div class="detail-item">
              <span class="detail-label">姓名</span>
              <span class="detail-value">{{ userStore.userInfo?.name || '-' }}</span>
            </div>
          </div>
        </el-card>
      </el-col>

      <el-col :span="16">
        <el-card>
          <template #header>
            <span class="card-title">修改密码</span>
          </template>
          <el-form
            ref="passwordFormRef"
            :model="passwordForm"
            :rules="passwordRules"
            label-width="100px"
            class="password-form"
          >
            <el-form-item label="原密码" prop="oldPassword">
              <el-input
                v-model="passwordForm.oldPassword"
                type="password"
                placeholder="请输入原密码"
                show-password
                style="max-width: 360px"
              />
            </el-form-item>
            <el-form-item label="新密码" prop="newPassword">
              <el-input
                v-model="passwordForm.newPassword"
                type="password"
                placeholder="请输入新密码（至少6位）"
                show-password
                style="max-width: 360px"
              />
            </el-form-item>
            <el-form-item label="确认密码" prop="confirmPassword">
              <el-input
                v-model="passwordForm.confirmPassword"
                type="password"
                placeholder="请再次输入新密码"
                show-password
                style="max-width: 360px"
              />
            </el-form-item>
            <el-form-item>
              <el-button
                type="primary"
                :loading="submitLoading"
                @click="handleUpdatePassword"
              >
                确认修改
              </el-button>
              <el-button @click="resetForm">重置</el-button>
            </el-form-item>
          </el-form>
        </el-card>

        <el-card class="logout-card">
          <div class="logout-section">
            <div class="logout-info">
              <h4>退出登录</h4>
              <p>退出后需要重新登录才能使用系统</p>
            </div>
            <el-button type="danger" :icon="SwitchButton" @click="handleLogout">
              退出登录
            </el-button>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { updatePassword, logout } from '@/api/user'

const router = useRouter()
const userStore = useUserStore()

const passwordFormRef = ref()
const submitLoading = ref(false)

const passwordForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})

const passwordRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, message: '密码长度不能少于6位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== passwordForm.newPassword) {
          callback(new Error('两次输入的密码不一致'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ]
}

function resetForm() {
  passwordForm.oldPassword = ''
  passwordForm.newPassword = ''
  passwordForm.confirmPassword = ''
  passwordFormRef.value?.resetFields()
}

async function handleUpdatePassword() {
  try {
    await passwordFormRef.value.validate()
    submitLoading.value = true
    await updatePassword({
      id: userStore.userInfo?.id,
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword,
      confirmPassword: passwordForm.confirmPassword
    })
    ElMessage.success('密码修改成功')
    resetForm()
  } catch (e) {
  } finally {
    submitLoading.value = false
  }
}

async function handleLogout() {
  try {
    await ElMessageBox.confirm('确定要退出登录吗？', '提示', {
      type: 'warning'
    })
    await logout()
    userStore.clearAuth()
    ElMessage.success('退出登录成功')
    router.push('/login')
  } catch (e) {
    if (e !== 'cancel') {
      userStore.clearAuth()
      router.push('/login')
    }
  }
}
</script>

<style scoped>
.profile-container {
  padding: 4px;
}

.profile-card {
  border-radius: 12px;
  text-align: center;
}

.avatar-section {
  padding: 24px 0 16px;
}

.user-name {
  font-size: 18px;
  font-weight: 600;
  color: #303133;
  margin: 12px 0 4px;
}

.user-role {
  color: #909399;
  font-size: 14px;
  margin: 0;
}

.user-detail {
  text-align: left;
}

.detail-item {
  display: flex;
  justify-content: space-between;
  padding: 12px 0;
  border-bottom: 1px solid #f5f5f5;
}

.detail-item:last-child {
  border-bottom: none;
}

.detail-label {
  color: #909399;
  font-size: 14px;
}

.detail-value {
  color: #303133;
  font-size: 14px;
  font-weight: 500;
}

.card-title {
  font-size: 15px;
  font-weight: 600;
  color: #303133;
}

.password-form {
  margin-top: 8px;
}

.logout-card {
  margin-top: 20px;
  border-radius: 12px;
}

.logout-section {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 8px 0;
}

.logout-info h4 {
  font-size: 15px;
  color: #303133;
  margin: 0 0 4px;
}

.logout-info p {
  font-size: 13px;
  color: #909399;
  margin: 0;
}
</style>
