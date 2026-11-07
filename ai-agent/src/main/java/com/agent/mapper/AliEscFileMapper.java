package com.agent.mapper;

import com.agent.pojo.entity.AliEscFile;
import com.agent.pojo.entity.TokenUsageRecord;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */

@Mapper
public interface AliEscFileMapper extends BaseMapper<AliEscFile> {


    List<AliEscFile> queryList(@Param("fileType") String fileType);

    AliEscFile selectFileById(@Param("id") Integer id );
}
