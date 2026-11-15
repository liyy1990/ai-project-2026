<template>
  <div class="hr-recruitment-page">
    <el-tabs v-model="activeTab" class="recruit-tabs">
      <!-- 模块一：HR招聘全流程 -->
      <el-tab-pane name="recruitment">
        <template #label>
          <span class="tab-label"><el-icon><Briefcase /></el-icon> HR招聘</span>
        </template>
        <div v-loading="loading" :element-loading-text="loadingText">
          <el-card shadow="never" class="header-card">
      <div class="header-bar">
        <div class="header-title">
          <el-icon :size="22" color="var(--primary-blue)"><Briefcase /></el-icon>
          <span class="header-label">HR 招聘全流程</span>
          <el-tag type="success" effect="light" size="small">9 步向导式</el-tag>
        </div>
        <div class="header-actions">
          <el-input
            v-model="loadThreadId" size="small" clearable
            placeholder="输入 threadId 恢复已有流程（含时间旅行线程）"
            class="load-thread-input" @keyup.enter="handleLoadThread"
          />
          <el-button size="small" type="primary" :icon="Search" @click="handleLoadThread">恢复流程</el-button>
          <el-tag v-if="threadId" type="info" effect="plain" size="small" class="thread-tag">
            {{ threadId }}
          </el-tag>
          <el-button size="small" :icon="Refresh" @click="handleReset">重置</el-button>
        </div>
      </div>
    </el-card>

    <!-- 步骤条：已完成=绿色(success)，当前=红色(error)，未执行=灰色(wait) -->
    <el-card shadow="never" class="steps-card">
      <el-steps :active="activeStep" finish-status="success" process-status="error" align-center>
        <el-step v-for="(s, i) in steps" :key="i" :title="s.title" :description="s.desc" />
      </el-steps>
    </el-card>

    <!-- 思考过程：SSE 实时执行日志 -->
    <el-card shadow="never" class="thinking-card" v-if="thinkingEvents.length > 0 || thinkingPanelVisible">
      <div class="thinking-header" @click="thinkingPanelVisible = !thinkingPanelVisible">
        <div class="thinking-title">
          <el-icon :size="18" color="var(--primary-blue)"><MagicStick /></el-icon>
          <span>思考过程（实时执行日志）</span>
          <el-tag v-if="currentRunningNode" type="warning" effect="plain" size="small" class="running-tag">
            正在执行：{{ friendlyNodeName(currentRunningNode) }}
          </el-tag>
          <el-tag v-else type="success" effect="plain" size="small">{{ thinkingEvents.length }} 个节点</el-tag>
        </div>
        <el-icon class="thinking-toggle" :class="{ 'is-expanded': thinkingPanelVisible }"><ArrowDown /></el-icon>
      </div>
      <div v-show="thinkingPanelVisible" class="thinking-body">
        <div class="thinking-timeline">
          <div
            v-for="(ev, idx) in thinkingEvents"
            :key="ev.id"
            class="thinking-item"
            :class="'status-' + ev.status"
          >
            <div class="thinking-dot"></div>
            <div class="thinking-content">
              <div class="thinking-line1">
                <span class="thinking-node">{{ ev.nodeLabel }}</span>
                <el-tag v-if="ev.type === 'interruption'" type="warning" size="small" effect="light">中断</el-tag>
                <el-tag v-else-if="ev.type === 'error'" type="danger" size="small" effect="light">异常</el-tag>
                <el-tag v-else type="success" size="small" effect="light">完成</el-tag>
                <span class="thinking-time">{{ ev.time }}</span>
              </div>
              <div v-if="ev.detail" class="thinking-detail">{{ ev.detail }}</div>
            </div>
          </div>
        </div>
      </div>
    </el-card>

    <el-card shadow="never" class="content-card">
      <!-- 步骤0：简历输入 -->
      <div v-show="activeStep === 0" class="step-content">
        <div class="section-title"><el-icon><Document /></el-icon><span>候选人信息</span></div>
        <el-form label-width="100px" class="resume-form">
          <el-form-item label="候选人姓名">
            <el-input v-model="candidateName" placeholder="选填，默认'候选人'" style="width: 300px" />
          </el-form-item>
          <el-form-item label="目标岗位" required>
            <el-input v-model="targetPosition" placeholder="如：Java后端开发工程师" style="width: 400px" />
          </el-form-item>
          <el-form-item label="简历来源" required>
            <div class="resume-source-row">
              <el-select
                v-model="selectedResumeFileId"
                placeholder="请从知识库中选择简历文件"
                style="width: 400px"
                filterable
                clearable
                :loading="resumeFilesLoading"
              >
                <el-option
                  v-for="file in resumeFiles"
                  :key="file.id"
                  :label="file.fileName"
                  :value="file.id"
                >
                  <span>{{ file.fileName }}</span>
                  <span class="resume-file-version">{{ file.version || '' }}</span>
                </el-option>
              </el-select>
              <el-button :icon="Refresh" link @click="loadResumeFiles">刷新</el-button>
            </div>
            <div class="resume-source-hint">
              简历需先在「RAG管理 → 知识库」以「简历」类型上传入库；启动后第一个节点会从向量数据库读取所选简历全文
            </div>
          </el-form-item>
          <el-form-item label="简历文本">
            <el-input
              v-model="resumeText" type="textarea" :rows="6"
              placeholder="可选：未选择上方简历文件时，可直接粘贴简历全文作为兜底输入"
              resize="vertical"
            />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :icon="VideoPlay" @click="handleStart">
              启动招聘流程（AI 解析 + 评分）
            </el-button>
          </el-form-item>
        </el-form>
      </div>

      <!-- 步骤1：评分确认 -->
      <div v-show="activeStep === 1" class="step-content">
        <div class="section-title"><el-icon><DataAnalysis /></el-icon><span>AI 评分结果汇总</span></div>

        <el-descriptions :column="2" border class="score-descriptions">
          <el-descriptions-item label="候选人">
            <strong>{{ candidateName || '-' }}</strong>
          </el-descriptions-item>
          <el-descriptions-item label="目标岗位">
            <el-tag effect="plain">{{ targetPosition || '-' }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="综合等级">
            <el-tag :type="gradeTagType(scoreGrade)" size="large">{{ scoreGrade || '-' }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="当前阶段">
            <el-tag type="warning" effect="plain">HITL：等待 HR 确认评分</el-tag>
          </el-descriptions-item>
        </el-descriptions>

        <div class="section-subtitle">📋 评分详情（供 HR 参考）</div>
        <div class="text-block score-summary">{{ scoreSummary || '暂无评分详情' }}</div>

        <div class="section-subtitle">✍️ 审批意见</div>
        <el-input
          v-model="scoreComment" type="textarea" :rows="3"
          placeholder="请填写评分审批意见（选填）"
          resize="vertical"
        />

        <div class="action-bar">
          <el-button type="primary" :icon="Check" @click="handleApproveScorePass">
            确认通过 → 笔试题
          </el-button>
          <el-button type="success" :icon="Promotion" @click="handleApproveScoreSkip">
            跳过笔试 → 直接面试
          </el-button>
          <el-button type="danger" :icon="Close" @click="openRejectDialog('score_approval_node')">
            拒绝
          </el-button>
        </div>
      </div>

      <!-- 步骤2：笔试答题 -->
      <div v-show="activeStep === 2" class="step-content">
        <div class="context-panel">
          <div class="context-row">
            <el-tag type="success" effect="plain" size="small">✅ 简历筛选</el-tag>
            <el-tag type="success" effect="plain" size="small">✅ AI 评分</el-tag>
            <el-tag type="danger" effect="dark" size="small">⏳ 笔试答题</el-tag>
          </div>
        </div>

        <div class="section-title"><el-icon><Document /></el-icon><span>笔试题（AI 根据评分结果生成）</span></div>
        <div class="text-block questions-block">{{ interviewQuestions || '暂无笔试题' }}</div>

        <div v-if="scoreSummary" class="context-bar">
          <el-tag type="info" effect="plain" size="small">评分等级：{{ scoreGrade }} · 候选人：{{ candidateName }}</el-tag>
        </div>

        <div class="section-title" style="margin-top:16px"><el-icon><EditPen /></el-icon><span>候选人作答</span></div>
        <el-input
          v-model="candidateAnswer" type="textarea" :rows="10"
          placeholder="请输入候选人的笔试答案"
          resize="vertical"
        />
        <div class="action-bar">
          <el-button type="primary" :icon="Upload" @click="handleSubmitAnswer">
            提交答案 → 进入一面
          </el-button>
        </div>
      </div>

      <!-- 步骤3：一面（人工） -->
      <div v-show="activeStep === 3" class="step-content">
        <div class="context-panel">
          <div class="context-row">
            <el-tag type="success" effect="plain" size="small">✅ 简历筛选</el-tag>
            <el-tag type="success" effect="plain" size="small">✅ AI 评分</el-tag>
            <el-tag v-if="interviewQuestions" type="success" effect="plain" size="small">✅ 笔试</el-tag>
            <el-tag type="danger" effect="dark" size="small">⏳ 一面（技术面）</el-tag>
          </div>
        </div>

        <div class="section-title"><el-icon><User /></el-icon><span>一面：AI 预填评估（只读参考）</span></div>
        <div class="text-block prefill-block">{{ firstPrefill || '暂无 AI 预填内容' }}</div>

        <div class="section-subtitle">✍️ 一面审批意见</div>
        <el-input
          v-model="firstComment" type="textarea" :rows="3"
          placeholder="请填写一面审批意见（选填）"
          resize="vertical"
        />

        <div class="action-bar">
          <el-button type="primary" :icon="Check" @click="handleFirstInterviewPass">
            通过 → 二面
          </el-button>
          <el-button type="danger" :icon="Close" @click="openRejectDialog('first_interview_node')">
            拒绝
          </el-button>
        </div>
      </div>

      <!-- 步骤4：二面（人工） -->
      <div v-show="activeStep === 4" class="step-content">
        <div class="context-panel">
          <div class="context-row">
            <el-tag type="success" effect="plain" size="small">✅ 简历筛选</el-tag>
            <el-tag type="success" effect="plain" size="small">✅ AI 评分</el-tag>
            <el-tag v-if="interviewQuestions" type="success" effect="plain" size="small">✅ 笔试</el-tag>
            <el-tag type="success" effect="plain" size="small">✅ 一面</el-tag>
            <el-tag type="danger" effect="dark" size="small">⏳ 二面（技术面）</el-tag>
          </div>
        </div>

        <div class="section-title"><el-icon><User /></el-icon><span>二面：AI 预填评估（只读参考）</span></div>
        <div class="text-block prefill-block">{{ secondPrefill || '暂无 AI 预填内容' }}</div>

        <div class="section-subtitle">✍️ 二面审批意见</div>
        <el-input
          v-model="secondComment" type="textarea" :rows="3"
          placeholder="请填写二面审批意见（选填）"
          resize="vertical"
        />

        <div class="action-bar">
          <el-button type="primary" :icon="Check" @click="handleSecondInterviewPass">
            通过 → HR 面
          </el-button>
          <el-button type="danger" :icon="Close" @click="openRejectDialog('second_interview_node')">
            拒绝
          </el-button>
        </div>
      </div>

      <!-- 步骤5：HR面（人工） -->
      <div v-show="activeStep === 5" class="step-content">
        <div class="context-panel">
          <div class="context-row">
            <el-tag type="success" effect="plain" size="small">✅ 简历筛选</el-tag>
            <el-tag type="success" effect="plain" size="small">✅ AI 评分</el-tag>
            <el-tag v-if="interviewQuestions" type="success" effect="plain" size="small">✅ 笔试</el-tag>
            <el-tag type="success" effect="plain" size="small">✅ 一面</el-tag>
            <el-tag type="success" effect="plain" size="small">✅ 二面</el-tag>
            <el-tag type="danger" effect="dark" size="small">⏳ HR 面</el-tag>
          </div>
        </div>

        <div class="section-title"><el-icon><UserFilled /></el-icon><span>HR 面：AI 预填评估（只读参考）</span></div>
        <div class="text-block prefill-block">{{ hrPrefill || '暂无 AI 预填内容' }}</div>

        <div class="section-subtitle">✍️ HR 面审批意见</div>
        <el-input
          v-model="hrComment" type="textarea" :rows="3"
          placeholder="请填写 HR 面审批意见（选填）"
          resize="vertical"
        />

        <div class="action-bar">
          <el-button type="primary" :icon="Check" @click="handleHrInterviewPass">
            通过 → 背调决策
          </el-button>
          <el-button type="danger" :icon="Close" @click="openRejectDialog('hr_interview_node')">
            拒绝
          </el-button>
        </div>
      </div>

      <!-- 步骤6：背调决策（人工） -->
      <div v-show="activeStep === 6" class="step-content">
        <div class="context-panel">
          <div class="context-row">
            <el-tag type="success" effect="plain" size="small">✅ 简历筛选</el-tag>
            <el-tag type="success" effect="plain" size="small">✅ AI 评分</el-tag>
            <el-tag v-if="interviewQuestions" type="success" effect="plain" size="small">✅ 笔试</el-tag>
            <el-tag type="success" effect="plain" size="small">✅ 一面</el-tag>
            <el-tag type="success" effect="plain" size="small">✅ 二面</el-tag>
            <el-tag type="success" effect="plain" size="small">✅ HR 面</el-tag>
            <el-tag type="danger" effect="dark" size="small">⏳ 背调决策</el-tag>
          </div>
        </div>

        <div class="section-title"><el-icon><Search /></el-icon><span>背调决策：AI 预填评估（只读参考）</span></div>
        <div class="text-block prefill-block">{{ bgPrefill || '暂无 AI 预填内容' }}</div>

        <div class="section-subtitle">✍️ 背调审批意见</div>
        <el-input
          v-model="bgComment" type="textarea" :rows="3"
          placeholder="请填写背调审批意见（选填）"
          resize="vertical"
        />

        <div class="action-bar">
          <el-button type="primary" :icon="Check" @click="handleBackgroundDecisionPass">
            通过 → Offer 审批
          </el-button>
          <el-button type="danger" :icon="Close" @click="openRejectDialog('background_decision_node')">
            拒绝
          </el-button>
        </div>
      </div>

      <!-- 步骤7：Offer 审批 -->
      <div v-show="activeStep === 7" class="step-content">
        <div class="context-panel">
          <div class="context-row">
            <el-tag type="success" effect="plain" size="small">✅ 简历筛选</el-tag>
            <el-tag type="success" effect="plain" size="small">✅ AI 评分</el-tag>
            <el-tag v-if="interviewQuestions" type="success" effect="plain" size="small">✅ 笔试</el-tag>
            <el-tag type="success" effect="plain" size="small">✅ 一面</el-tag>
            <el-tag type="success" effect="plain" size="small">✅ 二面</el-tag>
            <el-tag type="success" effect="plain" size="small">✅ HR 面</el-tag>
            <el-tag type="success" effect="plain" size="small">✅ 背调</el-tag>
            <el-tag type="danger" effect="dark" size="small">⏳ Offer 审批</el-tag>
          </div>
        </div>

        <div class="section-title"><el-icon><Promotion /></el-icon><span>Offer 内容（AI 生成，可修改后提交）</span></div>
        <div class="section-subtitle">📄 AI 原文（只读参考）</div>
        <div class="text-block offer-block">{{ offerContent || '暂无 Offer 内容' }}</div>

        <div class="section-title" style="margin-top:16px"><el-icon><EditPen /></el-icon><span>Offer 修改内容（留空则使用原文）</span></div>
        <el-input
          v-model="offerContentModified" type="textarea" :rows="10"
          placeholder="如需修改 Offer，请在此编辑；留空则使用 AI 生成的原文"
          resize="vertical"
        />

        <div class="action-bar">
          <el-button type="primary" :icon="Check" @click="handleApproveOffer">
            审批通过并发送 Offer
          </el-button>
          <el-button type="danger" :icon="Close" @click="openRejectDialog('offer_approval_node')">
            拒绝
          </el-button>
        </div>
      </div>

      <!-- 步骤8：最终结果 -->
      <div v-show="activeStep === 8" class="step-content">
        <el-result
          :icon="finalIsSuccess ? 'success' : 'error'"
          :title="finalTitle"
          :sub-title="finalSubtitle"
        >
          <template #extra>
            <div v-if="finalIsSuccess" class="result-success-info">
              <el-descriptions :column="2" border>
                <el-descriptions-item label="候选人">{{ candidateName || '-' }}</el-descriptions-item>
                <el-descriptions-item label="岗位">{{ targetPosition || '-' }}</el-descriptions-item>
                <el-descriptions-item label="评分等级">{{ scoreGrade || '-' }}</el-descriptions-item>
                <el-descriptions-item label="状态"><el-tag type="success">Offer 已发送</el-tag></el-descriptions-item>
              </el-descriptions>
            </div>
            <div class="final-content">
              <pre class="text-block final-block">{{ finalContent || '暂无详细内容' }}</pre>
            </div>
            <el-button type="primary" :icon="Refresh" @click="handleReset">
              开始新一轮招聘
            </el-button>
          </template>
        </el-result>
      </div>
    </el-card>

    <!-- 拒绝弹窗 -->
    <el-dialog v-model="rejectDialogVisible" title="拒绝原因" width="500px">
      <div class="reject-tip">
        {{ rejectTipText }}
      </div>
      <el-input v-model="rejectReasonInput" type="textarea" :rows="4" placeholder="请填写拒绝原因" />
      <template #footer>
        <el-button @click="rejectDialogVisible = false">取消</el-button>
        <el-button type="danger" @click="confirmReject">确认拒绝</el-button>
      </template>
    </el-dialog>
        </div>
      </el-tab-pane>

      <!-- 模块二：流程回滚 -->
      <el-tab-pane name="rollback" lazy>
        <template #label>
          <span class="tab-label"><el-icon><RefreshLeft /></el-icon> 流程回滚</span>
        </template>
        <HrRecruitmentRollback @rollback-success="handleRollbackSuccess" />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import {
  Briefcase, Refresh, VideoPlay, Check, Close, DataAnalysis,
  Document, EditPen, Promotion, Upload, User, UserFilled, Search, RefreshLeft,
  MagicStick, ArrowDown
} from '@element-plus/icons-vue'
import {
  startRecruitment, startRecruitmentStream, approveScore, submitAnswer,
  approveOffer, rejectRecruitment,
  firstInterview, secondInterview, hrInterview, backgroundDecision,
  getRecruitmentStatus,
  getResumeFiles
} from '@/api/recruitment'
import HrRecruitmentRollback from './HrRecruitmentRollback.vue'

/** 当前激活模块：recruitment=HR招聘全流程 | rollback=流程回滚 */
const activeTab = ref('recruitment')

const activeStep = ref(0)
const loading = ref(false)
const loadingText = ref('正在处理，请稍候...')
const threadId = ref('')

const resumeText = ref('')
const targetPosition = ref('')
const candidateName = ref('')

/** 简历来源：从知识库（向量库）手动选择的简历文件 */
const resumeFiles = ref([])
const resumeFilesLoading = ref(false)
const selectedResumeFileId = ref('')

const scoreSummary = ref('')
const scoreGrade = ref('')
const scoreComment = ref('')

const interviewQuestions = ref('')
const candidateAnswer = ref('')

const firstPrefill = ref('')
const firstComment = ref('')

const secondPrefill = ref('')
const secondComment = ref('')

const hrPrefill = ref('')
const hrComment = ref('')

const bgPrefill = ref('')
const bgComment = ref('')

const offerContent = ref('')
const offerContentModified = ref('')

const finalDecision = ref('')
const finalContent = ref('')

const rejectDialogVisible = ref(false)
const rejectReasonInput = ref('')
/** 当前拒绝目标节点名（如 score_approval_node） */
const rejectTarget = ref('')

// ==================== 思考过程（SSE 实时执行日志） ====================
/** 思考过程事件列表，按节点执行顺序追加 */
const thinkingEvents = ref([])
/** 思考过程面板是否展开 */
const thinkingPanelVisible = ref(false)
/** 当前正在执行的节点（用于展示 Loading 状态） */
const currentRunningNode = ref('')

/** 后端节点名 → 中文友好名映射 */
const NODE_NAME_MAP = {
  '__START__': '流程开始',
  '__END__': '流程结束',
  'parse_resume_node': '解析简历',
  'screen_resume_node': '简历初筛',
  'java_scorer_node': 'Java 能力评分',
  'frontend_scorer_node': '前端能力评分',
  'algorithm_scorer_node': '算法能力评分',
  'culture_scorer_node': '文化匹配评分',
  'experience_scorer_node': '工作经验评分',
  'score_aggregator_node': '评分汇总',
  'score_approval_node': '评分确认（HITL）',
  'generate_questions_node': '生成笔试题',
  'send_questions_node': '发送笔试题',
  'candidate_submit_node': '候选人作答（HITL）',
  'answer_score_node': '答案评分',
  'first_interview_node': '一面评估（HITL）',
  'second_interview_node': '二面评估（HITL）',
  'hr_interview_node': 'HR 面评估（HITL）',
  'background_decision_node': '背调决策（HITL）',
  'offer_generator_node': '生成 Offer',
  'offer_approval_node': 'Offer 审批（HITL）',
  'send_offer_node': '发送 Offer',
  'send_rejection_node': '发送拒信'
}

function friendlyNodeName(node) {
  if (!node) return '未知节点'
  return NODE_NAME_MAP[node] || node
}

/** 把一个 SSE 节点事件转换成思考过程条目 */
function appendThinkingEvent(evt) {
  const type = evt.type
  const item = {
    id: Date.now() + '-' + Math.random().toString(36).slice(2, 7),
    node: evt.node,
    nodeLabel: friendlyNodeName(evt.node),
    type,
    status: 'done',
    time: new Date().toLocaleTimeString(),
    detail: null
  }
  if (type === 'interruption') {
    item.status = 'interrupted'
    item.detail = evt.interviewQuestions ? `笔试题已生成，等待候选人作答` : `流程中断于「${item.nodeLabel}」，等待人工确认`
  } else if (type === 'error') {
    item.status = 'error'
    item.detail = evt.message || '执行异常'
  }
  thinkingEvents.value.push(item)
  // 限制条数，避免 DOM 过大
  if (thinkingEvents.value.length > 200) {
    thinkingEvents.value.splice(0, thinkingEvents.value.length - 200)
  }
}

const steps = [
  { title: '简历输入', desc: '填写简历/岗位/姓名' },
  { title: '评分确认', desc: 'HR 确认 AI 评分结果' },
  { title: '笔试答题', desc: '候选人提交笔试题答案' },
  { title: '一面（人工）', desc: '技术面评估' },
  { title: '二面（人工）', desc: '技术面评估' },
  { title: 'HR面（人工）', desc: 'HR 综合评估' },
  { title: '背调决策', desc: '背景调查决策' },
  { title: 'Offer 审批', desc: 'HR 审批 Offer' },
  { title: '最终结果', desc: '发送 Offer / 拒绝通知' }
]

const finalIsSuccess = computed(() =>
  finalDecision.value === 'OFFER_SENT'
)

const finalTitle = computed(() =>
  finalIsSuccess.value ? 'Offer 已发送' : '流程已终止'
)

const finalSubtitle = computed(() =>
  finalIsSuccess.value ? '候选人已收到 Offer 通知' : '该候选人未被录用'
)

/** 拒绝提示文案映射（按节点名匹配） */
const rejectTipText = computed(() => {
  const tips = {
    score_approval_node: 'HR 拒绝评分 → 候选人未通过初筛，流程终止',
    first_interview_node: '一面未通过 → 流程终止',
    second_interview_node: '二面未通过 → 流程终止',
    hr_interview_node: 'HR 面未通过 → 流程终止',
    background_decision_node: '背调未通过 → 流程终止',
    offer_approval_node: 'HR 拒绝 Offer → 候选人未被录用，流程终止'
  }
  return tips[rejectTarget.value] || '流程终止'
})

async function loadResumeFiles() {
  resumeFilesLoading.value = true
  try {
    const res = await getResumeFiles()
    resumeFiles.value = Array.isArray(res) ? res : (res?.data || [])
    if (resumeFiles.value.length === 0) {
      ElMessage.warning('知识库中暂无「简历」类型文件，请先到「RAG管理 → 知识库」以上传简历')
    }
  } catch (e) {
    ElMessage.error(e?.message || '简历文件列表加载失败')
  } finally {
    resumeFilesLoading.value = false
  }
}

async function handleStart() {
  if (!selectedResumeFileId.value && !resumeText.value.trim()) {
    ElMessage.warning('请选择简历文件，或直接输入简历文本')
    return
  }
  if (!targetPosition.value.trim()) { ElMessage.warning('请输入目标岗位'); return }

  // 重置思考过程面板，准备接收新一轮 SSE 事件
  thinkingEvents.value = []
  thinkingPanelVisible.value = true
  currentRunningNode.value = ''

  loading.value = true
  loadingText.value = '正在解析简历并进行 AI 评分，请稍候（约 30-60 秒）...'

  const payload = {
    targetPosition: targetPosition.value,
    candidateName: candidateName.value || '候选人'
  }
  if (selectedResumeFileId.value) {
    // 简历来自向量库：后端第一个节点按文件ID读取分块全文
    const selected = resumeFiles.value.find((f) => f.id === selectedResumeFileId.value)
    payload.resumeFileId = selectedResumeFileId.value
    payload.resumeFileName = selected?.fileName || ''
  } else {
    payload.resumeText = resumeText.value
  }

  // 本轮流是否已命中 HITL 中断：命中后 SSE 结束属于流程暂停，不能当作流程完成
  let interruptedInRun = false

  try {
    await startRecruitmentStream(payload, {
      onNode(evt) {
        // 普通节点或中断节点：追加到思考过程
        appendThinkingEvent(evt)
        currentRunningNode.value = evt.node
        if (evt.type === 'interruption') {
          interruptedInRun = true
          // SSE 中断事件只带 node + threadId，业务字段需通过 /status 拉取
          const tid = evt.threadId
          if (tid) {
            threadId.value = tid
            // 异步拉取完整中断数据（含 score_summary / 笔试题 / prefill 等）并跳转步骤
            getRecruitmentStatus(tid)
              .then((res) => handleTerminal(res?.data ?? res))
              .catch((e) => ElMessage.error('加载中断状态失败：' + (e?.message || '')))
          } else {
            routeInterruptedNode(evt)
          }
        }
      },
      onComplete(evt) {
        // 已中断的流程只是挂起，等人工提交后由审批接口继续推进，不能显示"流程结束"
        if (interruptedInRun) return
        threadId.value = evt.threadId || ''
        appendThinkingEvent({ type: 'node', node: '__END__' })
        currentRunningNode.value = ''
        // 流程状态枚举（filter_pass/rejected 等）会与 SSE 三态语义冲突，必须剥离，
        // 否则 evt.status 会覆盖 'done' 导致误入 rejected 分支
        const { status: _stateStatus, ...rest } = evt
        const data = { status: 'done', ...rest }
        handleTerminal(data)
      },
      onError(evt) {
        appendThinkingEvent(evt)
        currentRunningNode.value = ''
        ElMessage.error('流程执行异常：' + (evt.message || '未知错误'))
      }
    })
  } catch (e) {
    ElMessage.error('启动失败：' + (e?.message || '未知错误'))
  } finally {
    loading.value = false
    currentRunningNode.value = ''
  }
}

async function handleApproveScorePass() {
  loading.value = true
  loadingText.value = '正在确认评分并生成笔试题，请稍候（可能跳过笔试直达面试）...'
  try {
    const res = await approveScore({
      threadId: threadId.value,
      approveResult: 'pass',
      approvalOpinion: scoreComment.value || ''
    })
    handleTerminal(res?.data ?? res)
  } catch (e) { ElMessage.error(e?.message || '确认失败') }
  finally { loading.value = false }
}

async function handleApproveScoreSkip() {
  loading.value = true
  loadingText.value = '正在跳过笔试，生成一面评估内容，请稍候...'
  try {
    const res = await approveScore({
      threadId: threadId.value,
      approveResult: 'skip',
      approvalOpinion: scoreComment.value || ''
    })
    handleTerminal(res?.data ?? res)
  } catch (e) { ElMessage.error(e?.message || '操作失败') }
  finally { loading.value = false }
}

async function handleSubmitAnswer() {
  if (!candidateAnswer.value.trim()) { ElMessage.warning('请输入笔试答案'); return }

  loading.value = true
  loadingText.value = '正在评分笔试答案，推进到下一步，请稍候...'
  try {
    const res = await submitAnswer({ threadId: threadId.value, answers: candidateAnswer.value })
    handleTerminal(res?.data ?? res)
  } catch (e) { ElMessage.error(e?.message || '提交失败') }
  finally { loading.value = false }
}

async function handleFirstInterviewPass() {
  loading.value = true
  loadingText.value = '正在提交一面审批，推进到后续阶段，请稍候...'
  try {
    const res = await firstInterview({
      threadId: threadId.value,
      approveResult: 'pass',
      approvalOpinion: firstComment.value || ''
    })
    handleTerminal(res?.data ?? res)
  } catch (e) { ElMessage.error(e?.message || '提交失败') }
  finally { loading.value = false }
}

async function handleSecondInterviewPass() {
  loading.value = true
  loadingText.value = '正在提交二面审批，推进到后续阶段，请稍候...'
  try {
    const res = await secondInterview({
      threadId: threadId.value,
      approveResult: 'pass',
      approvalOpinion: secondComment.value || ''
    })
    handleTerminal(res?.data ?? res)
  } catch (e) { ElMessage.error(e?.message || '提交失败') }
  finally { loading.value = false }
}

async function handleHrInterviewPass() {
  loading.value = true
  loadingText.value = '正在提交 HR 面审批，推进到后续阶段，请稍候...'
  try {
    const res = await hrInterview({
      threadId: threadId.value,
      approveResult: 'pass',
      approvalOpinion: hrComment.value || ''
    })
    handleTerminal(res?.data ?? res)
  } catch (e) { ElMessage.error(e?.message || '提交失败') }
  finally { loading.value = false }
}

async function handleBackgroundDecisionPass() {
  loading.value = true
  loadingText.value = '正在提交背调决策，生成 Offer 内容，请稍候...'
  try {
    const res = await backgroundDecision({
      threadId: threadId.value,
      approveResult: 'pass',
      approvalOpinion: bgComment.value || ''
    })
    handleTerminal(res?.data ?? res)
  } catch (e) { ElMessage.error(e?.message || '提交失败') }
  finally { loading.value = false }
}

async function handleApproveOffer() {
  loading.value = true
  loadingText.value = '正在审批 Offer 并发送通知给候选人...'
  try {
    // 后端 ApproveOfferRequest 仅接受 threadId + offerText，使用修改后内容（留空则用原文）
    const offerText = offerContentModified.value.trim() || offerContent.value
    const res = await approveOffer({
      threadId: threadId.value,
      offerText
    })
    handleTerminal(res?.data ?? res)
  } catch (e) { ElMessage.error(e?.message || '审批失败') }
  finally { loading.value = false }
}

function openRejectDialog(targetNode) {
  rejectTarget.value = targetNode
  rejectReasonInput.value = ''
  rejectDialogVisible.value = true
}

async function confirmReject() {
  if (!rejectReasonInput.value.trim()) { ElMessage.warning('请填写拒绝原因'); return }
  loading.value = true
  loadingText.value = '正在处理拒绝请求...'
  try {
    // 后端 RecruitmentApproveRequest：approvalOpinion 为拒绝原因，stage 为节点名
    const res = await rejectRecruitment({
      threadId: threadId.value,
      approvalOpinion: rejectReasonInput.value,
      stage: rejectTarget.value
    })
    rejectDialogVisible.value = false
    handleTerminal(res?.data ?? res)
  } catch (e) { ElMessage.error(e?.message || '拒绝操作失败') }
  finally { loading.value = false }
}

function routeInterruptedNode(data) {
  const node = data.node
  // 将中断节点的业务字段填充到响应式变量，并跳转步骤
  switch (node) {
    case 'score_approval_node':
      scoreSummary.value = data.score_summary || ''
      scoreGrade.value = data.score_grade || ''
      activeStep.value = 1
      ElMessage.success('简历解析 + AI 评分完成，等待 HR 确认')
      return true
    case 'candidate_submit_node':
      interviewQuestions.value = data.interview_questions || ''
      activeStep.value = 2
      ElMessage.success('笔试题已生成，请候选人作答')
      return true
    case 'first_interview_node':
      firstPrefill.value = data.first_prefill || ''
      activeStep.value = 3
      ElMessage.success('进入一面阶段，请面试官确认')
      return true
    case 'second_interview_node':
      secondPrefill.value = data.second_prefill || ''
      activeStep.value = 4
      ElMessage.success('一面通过，进入二面阶段')
      return true
    case 'hr_interview_node':
      hrPrefill.value = data.hr_prefill || ''
      activeStep.value = 5
      ElMessage.success('二面通过，进入 HR 面阶段')
      return true
    case 'background_decision_node':
      bgPrefill.value = data.bg_prefill || ''
      activeStep.value = 6
      ElMessage.success('HR 面通过，进入背调决策阶段')
      return true
    case 'offer_approval_node':
      offerContent.value = data.offer_content || ''
      offerContentModified.value = data.offer_content || ''
      activeStep.value = 7
      ElMessage.success('背调通过，进入 Offer 审批阶段')
      return true
    default:
      return false
  }
}

function handleTerminal(data) {
  if (data.status === 'rejected') {
    finalDecision.value = 'REJECTED'
    const reason = data.approval_opinion || data.reason || '无'
    finalContent.value = `${data.message || '流程已终止'}\n拒绝原因：${reason}`
    activeStep.value = 8
    ElMessage.warning('流程已终止')
    return true
  }
  if (data.status === 'done') {
    finalDecision.value = data.final_decision || ''
    // SSE complete 事件现在会携带后端 enrichWithStateData 提取的 rejectMsg / offerMsg；
    // 非 SSE 路径（buildResult）则统一放在 content 里，按优先级兜底
    finalContent.value = data.rejectMsg || data.offerMsg || data.content || data.message || '流程已完成'
    activeStep.value = 8
    if (finalDecision.value === 'OFFER_SENT') {
      ElMessage.success('Offer 已发送，招聘流程完成')
    } else {
      ElMessage.warning('该候选人未被录用，流程已结束')
    }
    return true
  }
  if (data.status === 'interrupted') {
    const matched = routeInterruptedNode(data)
    if (!matched) {
      ElMessage.info(`流程中断于节点：${data.node}，请查看页面内容继续操作`)
    }
    return true
  }
  ElMessage.info('当前状态：' + (data.status || '未知'))
  return false
}

function handleReset() {
  activeStep.value = 0
  loading.value = false
  loadingText.value = '正在处理，请稍候...'
  threadId.value = ''
  resumeText.value = ''
  selectedResumeFileId.value = ''
  targetPosition.value = ''
  candidateName.value = ''
  scoreSummary.value = ''
  scoreGrade.value = ''
  scoreComment.value = ''
  interviewQuestions.value = ''
  candidateAnswer.value = ''
  firstPrefill.value = ''
  firstComment.value = ''
  secondPrefill.value = ''
  secondComment.value = ''
  hrPrefill.value = ''
  hrComment.value = ''
  bgPrefill.value = ''
  bgComment.value = ''
  offerContent.value = ''
  offerContentModified.value = ''
  finalDecision.value = ''
  finalContent.value = ''
  rejectDialogVisible.value = false
  rejectReasonInput.value = ''
  rejectTarget.value = ''
  thinkingEvents.value = []
  thinkingPanelVisible.value = false
  currentRunningNode.value = ''
}

function gradeTagType(g) {
  if (!g) return 'info'
  const upper = String(g).toUpperCase()
  if (upper.includes('A')) return 'success'
  if (upper.includes('B')) return 'warning'
  return 'info'
}

// 流程回滚模块回滚成功后：切换到 HR招聘 模块并加载新线程状态
async function handleRollbackSuccess(newThreadId) {
  activeTab.value = 'recruitment'
  threadId.value = newThreadId
  await loadThreadStatus(newThreadId, '正在加载回滚后的流程状态...')
}

// ==================== 流程状态恢复（修复：刷新/异常后 replay 线程无法继续推进） ====================

const SS_KEY = 'hr_recruit_flow_thread'
const loadThreadId = ref('')

/** 从后端加载 threadId 的实时状态并跳到对应步骤 */
async function loadThreadStatus(tid, loadingTextMsg) {
  loading.value = true
  loadingText.value = loadingTextMsg || '正在加载流程状态...'
  try {
    const res = await getRecruitmentStatus(tid)
    handleTerminal(res?.data ?? res)
    return true
  } catch (e) {
    ElMessage.error('加载流程状态失败：' + (e?.message || ''))
    return false
  } finally {
    loading.value = false
  }
}

/** 手动输入 threadId 恢复已有流程（兼容粘贴完整 Redis key） */
async function handleLoadThread() {
  const raw = (loadThreadId.value || '').trim()
  if (!raw) { ElMessage.warning('请输入 threadId'); return }
  const idx = raw.indexOf('RECRUITMENT-')
  const tid = idx > 0 ? raw.slice(idx) : raw
  const ok = await loadThreadStatus(tid, '正在恢复流程，定位中断节点...')
  if (ok) {
    threadId.value = tid
    loadThreadId.value = ''
    activeTab.value = 'recruitment'
  }
}

// threadId 变化时持久化到 sessionStorage：页面刷新/意外重载后自动恢复当前推进位置
watch(threadId, (v) => {
  if (v) sessionStorage.setItem(SS_KEY, v)
  else sessionStorage.removeItem(SS_KEY)
})

onMounted(async () => {
  loadResumeFiles()
  const saved = sessionStorage.getItem(SS_KEY)
  if (saved) {
    threadId.value = saved
    await loadThreadStatus(saved, '正在恢复上次流程进度...')
  }
})
</script>

<style scoped>
.hr-recruitment-page {
  display: flex;
  flex-direction: column;
  min-height: calc(100vh - 120px);
}

.resume-source-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.resume-file-version {
  float: right;
  margin-left: 12px;
  color: #909399;
  font-size: 12px;
}

.resume-source-hint {
  margin-top: 4px;
  font-size: 12px;
  color: #909399;
  line-height: 1.5;
}

.recruit-tabs :deep(.el-tabs__header) {
  margin-bottom: 16px;
}
.tab-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 15px;
  font-weight: 500;
}

.header-card { border-radius: 8px; }
.header-bar { display: flex; justify-content: space-between; align-items: center; }
.header-title { display: flex; align-items: center; gap: 8px; }
.header-label { font-size: 18px; font-weight: 600; color: var(--el-text-color-primary); }
.header-actions { display: flex; align-items: center; gap: 12px; }
.load-thread-input { width: 300px; }
.thread-tag { max-width: 320px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

.steps-card { border-radius: 8px; }
.content-card { border-radius: 8px; flex: 1; min-height: 400px; }

/* ============ 思考过程面板 ============ */
.thinking-card {
  border-radius: 8px;
  margin-bottom: 12px;
}
.thinking-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  cursor: pointer;
  user-select: none;
}
.thinking-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 15px;
  font-weight: 600;
}
.running-tag { margin-left: 8px; }
.thinking-toggle {
  transition: transform 0.2s ease;
  color: var(--el-text-color-secondary);
}
.thinking-toggle.is-expanded { transform: rotate(180deg); }

.thinking-body {
  margin-top: 12px;
  max-height: 360px;
  overflow-y: auto;
  padding: 4px 0;
}
.thinking-timeline {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.thinking-item {
  display: flex;
  gap: 10px;
  align-items: flex-start;
}
.thinking-dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  margin-top: 6px;
  flex-shrink: 0;
  background: var(--el-color-success);
}
.thinking-item.status-interrupted .thinking-dot { background: var(--el-color-warning); }
.thinking-item.status-error .thinking-dot { background: var(--el-color-danger); }

.thinking-content { flex: 1; min-width: 0; }
.thinking-line1 {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.thinking-node {
  font-weight: 600;
  font-size: 14px;
  color: var(--el-text-color-primary);
}
.thinking-time {
  font-size: 12px;
  color: var(--el-text-color-placeholder);
  margin-left: auto;
}
.thinking-detail {
  margin-top: 4px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
  line-height: 1.6;
}

.step-content { min-height: 350px; }

.resume-form { max-width: 850px; }

.section-title {
  display: flex; align-items: center; gap: 6px;
  font-size: 15px; font-weight: 600; margin-bottom: 12px;
  color: var(--el-text-color-primary);
}

.section-subtitle {
  font-size: 13px; font-weight: 500; margin: 12px 0 8px;
  color: var(--el-text-color-secondary);
}

.context-bar { display: flex; margin-top: 12px; }
.context-panel {
  display: flex; flex-wrap: wrap; gap: 8px;
  padding: 12px 16px; background: var(--el-fill-color-light);
  border-radius: 6px; margin-bottom: 16px;
}
.context-row { display: flex; flex-wrap: wrap; gap: 8px; }

.score-descriptions { margin-bottom: 16px; }

.text-block {
  background: var(--el-fill-color-light);
  border-radius: 6px; padding: 16px;
  white-space: pre-wrap; word-break: break-word;
  font-size: 14px; line-height: 1.8;
  max-height: 400px; overflow-y: auto;
}

.score-summary { min-height: 80px; }
.questions-block { min-height: 120px; margin-bottom: 8px; }
.offer-block { min-height: 160px; }
.prefill-block { min-height: 120px; }

.reject-tip {
  padding: 8px 12px; background: var(--el-color-danger-light-9);
  color: var(--el-color-danger); border-radius: 4px;
  font-size: 13px; margin-bottom: 12px;
}

.action-bar { margin-top: 20px; display: flex; gap: 12px; flex-wrap: wrap; }

.result-success-info { margin-bottom: 12px; }
.final-content { margin: 12px 0; }
.final-block { text-align: left; max-height: 320px; }
</style>
