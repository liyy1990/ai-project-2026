package com.finance.service.impl;

import com.ai.entity.User;
import com.ai.enums.ErrorTypeEnum;
import com.ai.pojo.resp.PageResponse;
import com.ai.utils.BusinessException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.finance.entity.FundPlan;
import com.finance.infrastructure.interceptor.UserContextHolder;
import com.finance.mapper.FundPlanMapper;
import com.finance.mapper.FinanceUserMapper;
import com.finance.pojo.dto.FundPlanPageDto;
import com.finance.service.FundPlanService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 资金计划服务实现
 */
@Slf4j
@Service
public class FundPlanServiceImpl extends ServiceImpl<FundPlanMapper, FundPlan>
        implements FundPlanService {

    /** 管理员用户名：可查看/操作全部资金计划 */
    private static final String ADMIN_USER_NAME = "admin";

    @Autowired
    private FinanceUserMapper financeUserMapper;

    @Override
    public PageResponse<FundPlan> pageQuery(FundPlanPageDto dto) {
        LambdaQueryWrapper<FundPlan> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.hasText(dto.getPlanNo()), FundPlan::getPlanNo, dto.getPlanNo())
                .like(StringUtils.hasText(dto.getPlanName()), FundPlan::getPlanName, dto.getPlanName())
                .eq(dto.getStatus() != null, FundPlan::getStatus, dto.getStatus());
        // 权限隔离：非 admin 只能看到本人创建的数据
        if (!isAdmin()) {
            wrapper.eq(FundPlan::getCreatedBy, currentUserId());
        }
        wrapper.orderByDesc(FundPlan::getCreatedAt);
        Page<FundPlan> page = page(new Page<>(dto.getPageNum(), dto.getPageSize()), wrapper);
        return new PageResponse<>(page.getTotal(), page.getRecords());
    }

    @Override
    public boolean addPlan(FundPlan fundPlan) {
        Long userId = currentUserId();
        fundPlan.setId(null);
        fundPlan.setCreatedBy(userId);
        fundPlan.setUpdatedBy(userId);
        if (fundPlan.getStatus() == null) {
            fundPlan.setStatus(1);
        }
        return save(fundPlan);
    }

    @Override
    public boolean updatePlan(FundPlan fundPlan) {
        if (fundPlan.getId() == null) {
            return false;
        }
        FundPlan exist = getById(fundPlan.getId());
        if (exist == null || !canOperate(exist)) {
            log.warn("[资金计划] 更新被拒绝：id={}，当前用户={}", fundPlan.getId(), UserContextHolder.getCurrentUserName());
            return false;
        }
        fundPlan.setCreatedBy(exist.getCreatedBy());
        fundPlan.setUpdatedBy(currentUserId());
        return updateById(fundPlan);
    }

    @Override
    public boolean deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        if (isAdmin()) {
            return removeByIds(ids);
        }
        Long userId = currentUserId();
        long owned = count(new LambdaQueryWrapper<FundPlan>()
                .in(FundPlan::getId, ids)
                .eq(FundPlan::getCreatedBy, userId));
        if (owned != ids.size()) {
            log.warn("[资金计划] 删除被拒绝：ids={}，当前用户={}", ids, UserContextHolder.getCurrentUserName());
            return false;
        }
        return removeByIds(ids);
    }

    @Override
    public FundPlan detail(Long id) {
        FundPlan plan = getById(id);
        if (plan == null || !canOperate(plan)) {
            return null;
        }
        return plan;
    }

    private boolean canOperate(FundPlan plan) {
        return isAdmin() || currentUserId().equals(plan.getCreatedBy());
    }

    private boolean isAdmin() {
        return ADMIN_USER_NAME.equalsIgnoreCase(UserContextHolder.getCurrentUserName());
    }

    /** JWT 只携带 userName，需回查 ai_user 解析出用户 ID */
    private Long currentUserId() {
        String userName = UserContextHolder.getCurrentUserName();
        if (userName == null || userName.isBlank()) {
            throw new BusinessException(ErrorTypeEnum.NOT_LOGIN_ERROR);
        }
        User user = financeUserMapper.selectOne(
                new QueryWrapper<User>().eq("user_name", userName).last("limit 1"));
        if (user == null) {
            throw new BusinessException(ErrorTypeEnum.NO_AUTH_ERROR, "当前用户不存在");
        }
        return user.getId().longValue();
    }
}
