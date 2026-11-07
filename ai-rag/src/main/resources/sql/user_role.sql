-- ============================================================
-- 用户角色权限隔离：新增角色字段
-- admin：管理员（可管理用户角色）
-- Official：正式用户（可正常使用系统功能）
-- casual：临时用户（新注册默认，只读）
-- ============================================================

ALTER TABLE ai_user
    ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'casual'
        COMMENT '角色：admin 管理员 / Official 正式用户 / casual 临时用户'
        AFTER status;

-- 已有账号按实际情况授权，例如把内置管理员设为 admin
UPDATE ai_user SET role = 'admin' WHERE user_name = 'admin';
