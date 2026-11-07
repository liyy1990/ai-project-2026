package com.ai.service;

import com.ai.entity.OperateLog;
import com.ai.pojo.dto.OperateLogDto;
import com.ai.pojo.resp.PageResponse;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * @Author LiYuanYuan
 * @Description: 操作日志服务接口
 * @Version 1.0
 */

public interface OperateLogService extends IService<OperateLog> {

    PageResponse pageQuery(OperateLogDto dto);

    boolean removeByIds(Long[] ids);
}
