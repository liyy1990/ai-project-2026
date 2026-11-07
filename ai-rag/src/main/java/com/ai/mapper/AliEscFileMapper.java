package com.ai.mapper;

import com.ai.entity.AliEscFile;
import com.ai.pojo.dto.AliEscFileDto;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: 阿里云ESC文件 Mapper 接口
 * @Version 1.0
 */
@Mapper
public interface AliEscFileMapper extends BaseMapper<AliEscFile> {

    int selectCount(AliEscFileDto dto);

    List<AliEscFile> queryList(AliEscFileDto dto);

    boolean removeByIds(List<Integer> ids);

    Integer selectCountByFileName(String filename);
}
