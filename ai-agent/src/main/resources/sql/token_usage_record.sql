-- Token 用量明细表（在 ai-db 中执行）
CREATE TABLE IF NOT EXISTS token_usage_record (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键',
    scene             VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '业务场景：travel/recruitment/sql/agent/async 等',
    thread_id         VARCHAR(128)          DEFAULT NULL COMMENT '会话线程ID',
    model             VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '模型名，如 qwen-max',
    prompt_tokens     INT          NOT NULL DEFAULT 0 COMMENT '输入 tokens',
    completion_tokens INT          NOT NULL DEFAULT 0 COMMENT '输出 tokens',
    total_tokens      INT          NOT NULL DEFAULT 0 COMMENT '合计 tokens',
    cost              DECIMAL(12, 6) NOT NULL DEFAULT 0 COMMENT '估算成本（元）',
    create_time       DATETIME     NOT NULL COMMENT '创建时间',
    KEY idx_scene_time (scene, create_time),
    KEY idx_model_time (model, create_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = 'Token 用量明细表';
