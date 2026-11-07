package com.ai.mapper;

import com.ai.entity.SensitiveWordsType;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: 敏感词类别 Mapper 接口
 * @Version 1.0
 */
@Mapper
public interface SensitiveWordsTypeMapper extends BaseMapper<SensitiveWordsType> {

    List<SensitiveWordsType> listAll();

    boolean removeByIds(List<Integer> ids);
}
