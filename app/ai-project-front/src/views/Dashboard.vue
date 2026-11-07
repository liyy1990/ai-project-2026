<template>
  <div class="dashboard-container">
    <el-row :gutter="20">
      <el-col :span="16">
        <el-card class="welcome-card">
          <div class="welcome-content">
            <div class="welcome-text">
              <h2>欢迎回来，{{ userStore.userInfo?.name || '用户' }} 👋</h2>
              <p>这是 AI 智能管理平台，您可以在此管理系统用户、查看数据统计。</p>
            </div>
            <div class="welcome-illustration">
              <el-icon :size="80" color="var(--primary-blue)"><DataAnalysis /></el-icon>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card class="stat-card" shadow="hover">
          <div class="stat-item">
            <div class="stat-icon" style="background: linear-gradient(135deg, #1e5fff, #4785ff);">
              <el-icon :size="24"><User /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-label">用户总数</div>
              <div class="stat-value">{{ stats.totalUsers }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20" class="stat-row">
      <el-col :span="8">
        <el-card class="stat-card" shadow="hover">
          <div class="stat-item">
            <div class="stat-icon" style="background: linear-gradient(135deg, #10b981, #34d399);">
              <el-icon :size="24"><CircleCheck /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-label">启用用户</div>
              <div class="stat-value">{{ stats.activeUsers }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card class="stat-card" shadow="hover">
          <div class="stat-item">
            <div class="stat-icon" style="background: linear-gradient(135deg, #f59e0b, #fbbf24);">
              <el-icon :size="24"><CircleClose /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-label">禁用用户</div>
              <div class="stat-value">{{ stats.disabledUsers }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card class="stat-card" shadow="hover">
          <div class="stat-item">
            <div class="stat-icon" style="background: linear-gradient(135deg, #8b5cf6, #a78bfa);">
              <el-icon :size="24"><Clock /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-label">最近登录</div>
              <div class="stat-value">{{ lastLogin }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20">
      <el-col :span="12">
        <el-card>
          <template #header>
            <span class="card-title">快捷操作</span>
          </template>
          <div class="quick-actions">
            <div class="action-item" @click="$router.push('/users')">
              <div class="action-icon" style="background: #e8f0ff; color: var(--primary-blue);">
                <el-icon :size="28"><User /></el-icon>
              </div>
              <span>用户管理</span>
            </div>
            <div class="action-item" @click="$router.push('/profile')">
              <div class="action-icon" style="background: #e6fffb; color: #13c2c2;">
                <el-icon :size="28"><UserFilled /></el-icon>
              </div>
              <span>个人中心</span>
            </div>
            <div class="action-item" @click="goToLogin">
              <div class="action-icon" style="background: #fff1f0; color: #f5222d;">
                <el-icon :size="28"><SwitchButton /></el-icon>
              </div>
              <span>退出登录</span>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card>
          <template #header>
            <span class="card-title">系统信息</span>
          </template>
          <div class="system-info">
            <div class="info-item">
              <span class="info-label">系统版本</span>
              <span class="info-value">v1.0.0</span>
            </div>
            <div class="info-item">
              <span class="info-label">前端框架</span>
              <span class="info-value">Vue 3 + Vite</span>
            </div>
            <div class="info-item">
              <span class="info-label">UI 组件库</span>
              <span class="info-value">Element Plus</span>
            </div>
            <div class="info-item">
              <span class="info-label">后端服务</span>
              <span class="info-value">Spring Boot</span>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { getUserList } from '@/api/user'

const router = useRouter()
const userStore = useUserStore()

const stats = ref({
  totalUsers: 0,
  activeUsers: 0,
  disabledUsers: 0
})

const lastLogin = ref('--')

async function loadStats() {
  try {
    const res = await getUserList({ pageNum: 1, pageSize: 1 })
    const total = res.data?.total || 0
    stats.value.totalUsers = total
  } catch (e) {
  }
}

function goToLogin() {
  userStore.clearAuth()
  router.push('/login')
}

onMounted(() => {
  loadStats()
})
</script>

<style scoped>
.dashboard-container {
  padding: 4px;
}

.welcome-card {
  border: none;
  border-radius: 12px;
  margin-bottom: 20px;
}

.welcome-content {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.welcome-text h2 {
  font-size: 22px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 8px;
}

.welcome-text p {
  font-size: 14px;
  color: #909399;
}

.stat-row {
  margin-bottom: 20px;
}

.stat-card {
  border-radius: 12px;
}

.stat-item {
  display: flex;
  align-items: center;
  gap: 16px;
}

.stat-icon {
  width: 52px;
  height: 52px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
}

.stat-label {
  font-size: 13px;
  color: #909399;
  margin-bottom: 4px;
}

.stat-value {
  font-size: 24px;
  font-weight: 600;
  color: #303133;
}

.card-title {
  font-size: 15px;
  font-weight: 600;
  color: #303133;
}

.quick-actions {
  display: flex;
  gap: 24px;
}

.action-item {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  padding: 20px 12px;
  border-radius: 10px;
  cursor: pointer;
  transition: all 0.25s;
  color: #606266;
  font-size: 13px;
}

.action-item:hover {
  background: #f5f7fa;
  transform: translateY(-2px);
}

.action-icon {
  width: 56px;
  height: 56px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.system-info {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.info-item {
  display: flex;
  justify-content: space-between;
  padding: 10px 0;
  border-bottom: 1px solid #f0f0f0;
}

.info-item:last-child {
  border-bottom: none;
}

.info-label {
  color: #909399;
  font-size: 14px;
}

.info-value {
  color: #303133;
  font-weight: 500;
  font-size: 14px;
}
</style>
