import { createRouter, createWebHistory } from 'vue-router'
import NProgress from 'nprogress'
import 'nprogress/nprogress.css'
import { useUserStore } from '@/stores/user'

NProgress.configure({ showSpinner: false })

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/Login.vue'),
    meta: { title: '登录', requiresAuth: false }
  },
  {
    path: '/',
    component: () => import('@/layouts/Layout.vue'),
    redirect: '/dashboard',
    meta: { requiresAuth: true },
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/Dashboard.vue'),
        meta: { title: '首页', icon: 'HomeFilled' }
      },
      {
        path: 'users',
        name: 'UserList',
        component: () => import('@/views/UserList.vue'),
        meta: { title: '用户管理', icon: 'User' }
      },
      {
        path: 'operate-logs',
        name: 'OperateLogList',
        component: () => import('@/views/OperateLogList.vue'),
        meta: { title: '操作日志', icon: 'Document' }
      },
      {
        path: 'knowledge',
        name: 'KnowledgeList',
        component: () => import('@/views/KnowledgeList.vue'),
        meta: { title: '知识库', icon: 'Reading' }
      },
      {
        path: 'sensitive-words',
        name: 'SensitiveWordsList',
        component: () => import('@/views/SensitiveWordsList.vue'),
        meta: { title: '敏感词管理', icon: 'Warning' }
      },
      {
        path: 'hot-words',
        name: 'HotWordList',
        component: () => import('@/views/HotWordList.vue'),
        meta: { title: '热词管理', icon: 'TrendCharts' }
      },
      {
        path: 'rag-chat',
        name: 'RagChat',
        component: () => import('@/views/RagChat.vue'),
        meta: { title: 'RAG对话', icon: 'ChatDotRound' }
      },
      {
        path: 'finance-knowledge',
        name: 'FinanceKnowledge',
        component: () => import('@/views/FinanceKnowledge.vue'),
        meta: { title: '金融知识库', icon: 'Reading' }
      },
      {
        path: 'finance-chat',
        name: 'FinanceChat',
        component: () => import('@/views/FinanceChat.vue'),
        meta: { title: '金融助手对话', icon: 'ChatDotRound' }
      },
      {
        path: 'finance-agent',
        name: 'FinanceAgent',
        component: () => import('@/views/FinanceAgent.vue'),
        meta: { title: '金融智能体', icon: 'Cpu' }
      },
      {
        path: 'finance-react/loan-panel',
        name: 'LoanPanel',
        component: () => import('@/views/react/LoanPanel.vue'),
        meta: { title: '运行面板', icon: 'VideoPlay' }
      },
      {
        path: 'finance-react/observability',
        name: 'Observability',
        component: () => import('@/views/react/Observability.vue'),
        meta: { title: '可观测', icon: 'DataLine' }
      },
      {
        path: 'finance-react/audit',
        name: 'ReactAudit',
        component: () => import('@/views/react/AuditLog.vue'),
        meta: { title: '工具审计', icon: 'Tickets' }
      },
      {
        path: 'finance-react/checkpoint',
        name: 'Checkpoint',
        component: () => import('@/views/react/Checkpoint.vue'),
        meta: { title: '断点续跑', icon: 'SwitchButton' }
      },
      {
        path: 'agent-chat',
        name: 'AgentChat',
        component: () => import('@/views/AgentChat.vue'),
        meta: { title: 'Agent对话', icon: 'ChatDotRound' }
      },
      {
        path: 'agent-small-tools',
        name: 'AgentSmallTools',
        component: () => import('@/views/AgentSmallTools.vue'),
        meta: { title: 'Agent小工具', icon: 'Tools' }
      },
      {
        path: 'sql-agent',
        name: 'SqlAgent',
        component: () => import('@/views/SqlAgent.vue'),
        meta: { title: 'SQL助手', icon: 'DataAnalysis' }
      },
      {
        path: 'hr-recruitment',
        name: 'HrRecruitment',
        component: () => import('@/views/HrRecruitment.vue'),
        meta: { title: 'HR招聘', icon: 'Briefcase' }
      },
      {
        path: 'token-usage',
        name: 'TokenUsage',
        component: () => import('@/views/TokenUsage.vue'),
        meta: { title: 'Token成本', icon: 'Coin' }
      },
      {
        path: 'profile',
        name: 'Profile',
        component: () => import('@/views/Profile.vue'),
        meta: { title: '我的', icon: 'UserFilled' }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/dashboard'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to, from, next) => {
  NProgress.start()
  const userStore = useUserStore()
  const token = userStore.token

  // 令牌已过期或旧版本令牌不含角色信息，清理后重新登录
  if (token && (userStore.isTokenExpired() || !userStore.role)) {
    userStore.clearAuth()
    next({ path: '/login', query: { redirect: to.fullPath } })
    return
  }

  if (to.meta.requiresAuth !== false && !token) {
    next({ path: '/login', query: { redirect: to.fullPath } })
  } else if (to.path === '/login' && token) {
    next({ path: '/dashboard' })
  } else {
    next()
  }
})

router.afterEach(() => {
  NProgress.done()
})

export default router
