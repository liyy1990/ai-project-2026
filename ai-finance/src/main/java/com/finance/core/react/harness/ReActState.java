package com.finance.core.react.harness;

/**
 * ReAct 生产级状态机 —— 文章 1.2 节五态模型
 *
 * <p>将 Agent 完整生命周期拆分为结构化、可管控、可监听的独立状态，
 * 状态流转、任务生命周期、系统调度全部由工程代码保证绝对确定性。</p>
 */
public enum ReActState {

    /**
     * PLANNING：推理决策态
     * 调用 LLM 完成任务复盘 → 信息缺口判断 → 下一步动作决策 → 工具参数生成
     * 唯一产出是「推理轨迹 + 结构化工具调用指令」，不执行任何外部操作
     */
    PLANNING,

    /**
     * ACTING：工具执行态
     * 系统接管 LLM 输出，调度工具引擎完成外部交互（API/DB/文件）
     * 模型不参与，全程由工程代码管控
     */
    ACTING,

    /**
     * OBSERVING：结果观测态
     * 接收/清洗/标准化工具返回 → 转化为 LLM 可识别的观测文本
     * 同时完成结果过滤、异常标记、内容截断
     */
    OBSERVING,

    /**
     * SUMMARIZING：上下文压缩态
     * 工程兜底状态（Demo 版本基本缺失）：
     * 当检测到上下文逼近窗口阈值、迭代轮次过多、历史信息冗余严重时，
     * 主动触发摘要压缩，将过往多轮 Thought/Action/Observation 精简为核心摘要
     */
    SUMMARIZING,

    /** FINISHED：任务目标完整达成 */
    FINISHED,

    /** ERROR：不可恢复异常（连续工具失败 / 参数非法 / 风控触发 / 超出最大迭代） */
    ERROR,

    /** PAUSED：HITL 审批暂停态（生产级扩展） */
    PAUSED
}
