<template>
  <el-container class="layout-container">
    <el-aside :width="isCollapse ? '64px' : '220px'" class="layout-aside">
      <div class="logo-container" @click="goHome">
        <el-icon class="logo-icon" :size="28"><Aim /></el-icon>
        <span v-show="!isCollapse" class="logo-text">AI 管理平台</span>
      </div>
      <el-menu
        :default-active="activeMenu"
        :default-openeds="defaultOpeneds"
        :collapse="isCollapse"
        :collapse-transition="false"
        background-color="#001529"
        text-color="#b8c7e0"
        active-text-color="#ffffff"
        router
        class="layout-menu"
      >
        <el-menu-item index="/dashboard">
          <el-icon><HomeFilled /></el-icon>
          <template #title>首页</template>
        </el-menu-item>
        <el-sub-menu index="basic-manage">
          <template #title>
            <el-icon><Setting /></el-icon>
            <span>基础模块</span>
          </template>
          <el-menu-item index="/users">
            <el-icon><User /></el-icon>
            <template #title>用户管理</template>
          </el-menu-item>
          <el-menu-item index="/operate-logs">
            <el-icon><Document /></el-icon>
            <template #title>操作日志</template>
          </el-menu-item>
          <el-menu-item index="/sensitive-words">
            <el-icon><Warning /></el-icon>
            <template #title>敏感词管理</template>
          </el-menu-item>
          <el-menu-item index="/hot-words">
            <el-icon><TrendCharts /></el-icon>
            <template #title>热词管理</template>
          </el-menu-item>
        </el-sub-menu>
        <el-sub-menu index="rag-manage">
          <template #title>
            <el-icon><Reading /></el-icon>
            <span>RAG管理</span>
          </template>
          <el-menu-item index="/knowledge">
            <el-icon><Reading /></el-icon>
            <template #title>知识库</template>
          </el-menu-item>
          <el-menu-item index="/rag-chat">
            <el-icon><ChatDotRound /></el-icon>
            <template #title>RAG对话</template>
          </el-menu-item>
        </el-sub-menu>
        <el-sub-menu index="finance-react">
          <template #title>
            <el-icon><Promotion /></el-icon>
            <span>金融模块</span>
          </template>
          <el-menu-item index="/finance-react/loan-panel">
            <el-icon><VideoPlay /></el-icon>
            <template #title>运行面板</template>
          </el-menu-item>
          <el-menu-item index="/finance-react/observability">
            <el-icon><DataLine /></el-icon>
            <template #title>可观测</template>
          </el-menu-item>
          <el-menu-item index="/finance-react/audit">
            <el-icon><Tickets /></el-icon>
            <template #title>工具审计</template>
          </el-menu-item>
          <el-menu-item index="/finance-react/checkpoint">
            <el-icon><SwitchButton /></el-icon>
            <template #title>断点续跑</template>
          </el-menu-item>
          <el-menu-item index="/finance-knowledge">
            <el-icon><Reading /></el-icon>
            <template #title>金融知识库</template>
          </el-menu-item>
          <el-menu-item index="/finance-chat">
            <el-icon><ChatDotRound /></el-icon>
            <template #title>金融助手对话</template>
          </el-menu-item>
          <el-menu-item index="/finance-agent">
            <el-icon><Cpu /></el-icon>
            <template #title>金融智能体</template>
          </el-menu-item>
        </el-sub-menu>
        <el-sub-menu index="agent-manage">
          <template #title>
            <el-icon><Cpu /></el-icon>
            <span>AGENT管理</span>
          </template>
          <el-menu-item index="/agent-chat">
            <el-icon><ChatDotRound /></el-icon>
            <template #title>Agent对话</template>
          </el-menu-item>
          <el-menu-item index="/agent-small-tools">
            <el-icon><Tools /></el-icon>
            <template #title>Agent小工具</template>
          </el-menu-item>
          <el-menu-item index="/sql-agent">
            <el-icon><DataAnalysis /></el-icon>
            <template #title>SQL助手</template>
          </el-menu-item>
          <el-menu-item index="/hr-recruitment">
            <el-icon><Briefcase /></el-icon>
            <template #title>HR招聘</template>
          </el-menu-item>
          <el-menu-item index="/token-usage">
            <el-icon><Coin /></el-icon>
            <template #title>Token成本</template>
          </el-menu-item>
        </el-sub-menu>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="layout-header">
        <div class="header-left">
          <el-icon
            class="collapse-btn"
            :size="20"
            @click="toggleCollapse"
          >
            <Fold v-if="!isCollapse" />
            <Expand v-else />
          </el-icon>
          <el-breadcrumb separator="/" class="header-breadcrumb">
            <el-breadcrumb-item :to="{ path: '/dashboard' }">首页</el-breadcrumb-item>
            <el-breadcrumb-item v-if="currentRouteMeta.title !== '首页'">
              {{ currentRouteMeta.title }}
            </el-breadcrumb-item>
          </el-breadcrumb>
        </div>
        <div class="header-right">
          <el-dropdown trigger="click" @command="handleCommand">
            <div class="user-info">
              <el-avatar :size="36" :style="{ background: 'var(--primary-blue)' }">
                <el-icon :size="18"><UserFilled /></el-icon>
              </el-avatar>
              <span class="username">{{ userStore.userInfo?.userName || '用户' }}</span>
              <el-tag
                size="small"
                effect="light"
                :type="roleTagType(userStore.role)"
                class="role-tag"
              >
                {{ roleLabel(userStore.role) }}
              </el-tag>
              <el-icon><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">
                  <el-icon><User /></el-icon>个人中心
                </el-dropdown-item>
                <el-dropdown-item command="logout" divided>
                  <el-icon><SwitchButton /></el-icon>退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="layout-main">
        <!-- 临时用户只读提示 -->
        <div v-if="userStore.isCasual" class="readonly-banner">
          <el-icon><Warning /></el-icon>
          <span>您当前为临时用户（只读），仅可浏览系统功能。如需操作请联系管理员开通权限。</span>
        </div>
        <router-view v-slot="{ Component }">
          <transition name="fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { roleLabel, roleTagType } from '@/utils/role'
import { ElMessageBox, ElMessage } from 'element-plus'
import { logout } from '@/api/user'
import {
  Aim, HomeFilled, User, Document, Reading, ChatDotRound,
  Warning, TrendCharts, Fold, Expand,
  ArrowDown, UserFilled, SwitchButton, Cpu, Tools, DataAnalysis, Briefcase,
  Promotion, VideoPlay, DataLine, Tickets, Setting
} from '@element-plus/icons-vue'
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const isCollapse = ref(false)
const activeMenu = computed(() => route.path)
const currentRouteMeta = computed(() => route.meta)

// 刷新页面时自动展开当前路由所属的二级菜单
const basicSubMenus = ['/users', '/operate-logs', '/sensitive-words', '/hot-words']
const ragSubMenus = ['/knowledge', '/rag-chat']
const financeReactSubMenus = ['/finance-react/loan-panel', '/finance-react/observability', '/finance-react/audit', '/finance-react/checkpoint',
  '/finance-knowledge', '/finance-chat', '/finance-agent']
const agentSubMenus = ['/agent-chat', '/agent-small-tools', '/sql-agent', '/hr-recruitment', '/token-usage']
const defaultOpeneds = computed(() => {
  const list = []
  if (basicSubMenus.includes(route.path)) list.push('basic-manage')
  if (ragSubMenus.includes(route.path)) list.push('rag-manage')
  if (financeReactSubMenus.includes(route.path)) list.push('finance-react')
  if (agentSubMenus.includes(route.path)) list.push('agent-manage')
  return list
})

function toggleCollapse() {
  isCollapse.value = !isCollapse.value
}

function goHome() {
  router.push('/dashboard')
}

async function handleCommand(command) {
  if (command === 'profile') {
    router.push('/profile')
  } else if (command === 'logout') {
    try {
      await ElMessageBox.confirm('确定要退出登录吗？', '提示', {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning'
      })
      await logout()
      userStore.clearAuth()
      ElMessage.success('退出登录成功')
      router.push('/login')
    } catch (e) {
      if (e !== 'cancel') {
        ElMessage.success('退出登录成功')
        userStore.clearAuth()
        router.push('/login')
      }
    }
  }
}
</script>

<style scoped>
.layout-container {
  height: 100vh;
}

.layout-aside {
  background-color: var(--sidebar-bg);
  transition: width 0.28s;
  overflow: hidden;
}

.logo-container {
  height: 60px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  color: #fff;
  cursor: pointer;
  border-bottom: 1px solid rgba(255, 255, 255, 0.06);
  white-space: nowrap;
}

.logo-icon {
  color: var(--primary-blue);
  flex-shrink: 0;
}

.logo-text {
  font-size: 16px;
  font-weight: 600;
  background: var(--bg-blue-gradient);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  background-clip: text;
}

.layout-menu {
  border-right: none;
  height: calc(100vh - 60px);
  overflow-y: auto;
  overflow-x: hidden;
}

.layout-menu:not(.el-menu--collapse) {
  width: 220px;
}

/* 自定义滚动条样式，适配深色侧边栏 */
.layout-menu::-webkit-scrollbar {
  width: 6px;
}
.layout-menu::-webkit-scrollbar-track {
  background: transparent;
}
.layout-menu::-webkit-scrollbar-thumb {
  background-color: rgba(255, 255, 255, 0.15);
  border-radius: 3px;
}
.layout-menu::-webkit-scrollbar-thumb:hover {
  background-color: rgba(255, 255, 255, 0.3);
}

:deep(.el-menu) {
  border-right: none;
  overflow-y: auto;
  overflow-x: hidden;
}

:deep(.el-menu-item) {
  height: 50px;
  line-height: 50px;
  border-radius: 0;
  margin: 0;
}

:deep(.el-menu-item:hover) {
  background-color: var(--sidebar-bg-hover) !important;
  color: #fff !important;
}

:deep(.el-menu-item.is-active) {
  background-color: var(--sidebar-active) !important;
  color: #fff !important;
  box-shadow: 0 2px 8px rgba(30, 95, 255, 0.4);
}

.layout-header {
  background-color: var(--header-bg);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
  box-shadow: 0 1px 4px rgba(0, 21, 41, 0.08);
  height: 60px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 20px;
}

.collapse-btn {
  cursor: pointer;
  color: #606266;
  transition: color 0.2s;
}

.collapse-btn:hover {
  color: var(--primary-blue);
}

.header-breadcrumb {
  font-size: 14px;
}

.header-right .user-info {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  padding: 4px 12px;
  border-radius: 20px;
  transition: background 0.2s;
}

.header-right .user-info:hover {
  background: #f5f7fa;
}

.username {
  font-size: 14px;
  color: #303133;
  font-weight: 500;
}

.layout-main {
  background-color: var(--content-bg);
  padding: 20px;
  overflow-y: auto;
}

.readonly-banner {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 16px;
  padding: 10px 16px;
  border-radius: 8px;
  background-color: #fdf6ec;
  border: 1px solid #faecd8;
  color: #b88230;
  font-size: 13px;
}

.role-tag {
  margin-left: 2px;
}

.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.2s ease;
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}
</style>
