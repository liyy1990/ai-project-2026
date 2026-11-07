package com.ai.mapper;

import com.ai.entity.SensitiveWords;
import com.ai.pojo.dto.SensitiveWordsDto;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: 敏感词 Mapper 接口
 * @Version 1.0
 */
@Mapper
public interface SensitiveWordsMapper extends BaseMapper<SensitiveWords> {

    int selectCount(SensitiveWordsDto dto);

    List<SensitiveWords> queryList(SensitiveWordsDto dto);

    boolean removeByIds(List<Integer> ids);
}
