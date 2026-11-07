package com.ai.mapper;

import com.ai.entity.OperateLog;
import com.ai.pojo.dto.OperateLogDto;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
@Mapper
public interface OperateLogMapper extends BaseMapper<OperateLog> {

    int selectCount(OperateLogDto dto);

    List<OperateLog> queryList(OperateLogDto dto);

    boolean removeByIds(List<Long> ids);
}
