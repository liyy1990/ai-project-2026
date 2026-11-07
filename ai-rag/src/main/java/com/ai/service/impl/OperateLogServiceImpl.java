package com.ai.service.impl;

import com.ai.entity.OperateLog;
import com.ai.mapper.OperateLogMapper;
import com.ai.pojo.dto.OperateLogDto;
import com.ai.pojo.resp.PageResponse;
import com.ai.service.OperateLogService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: 操作日志服务接口
 * @Version 1.0
 */
@Service
public class OperateLogServiceImpl extends ServiceImpl<OperateLogMapper, OperateLog>
        implements OperateLogService {

    @Autowired
    private OperateLogMapper operateLogMapper;
    @Override
    public PageResponse pageQuery(OperateLogDto dto) {
        OperateLog operateLog = new OperateLog();
        BeanUtils.copyProperties(dto, operateLog);
        dto.setPageNum((dto.getPageNum() - 1) * dto.getPageSize());
        //开始分页查询
        int total = operateLogMapper.selectCount(dto);
        List<OperateLog> userList = operateLogMapper.queryList(dto);
        return new PageResponse(total, userList);
    }

    @Override
    public boolean removeByIds(Long[] ids) {
       return operateLogMapper.removeByIds(Arrays.asList(ids));
    }
}
