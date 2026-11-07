package com.ai.service.impl;

import com.ai.entity.SensitiveWordsType;
import com.ai.mapper.SensitiveWordsTypeMapper;
import com.ai.service.SensitiveWordsTypeService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: 敏感词类别服务实现
 * @Version 1.0
 */
@Slf4j
@Service
public class SensitiveWordsTypeServiceImpl extends ServiceImpl<SensitiveWordsTypeMapper, SensitiveWordsType>
        implements SensitiveWordsTypeService {

    @Autowired
    private SensitiveWordsTypeMapper sensitiveWordsTypeMapper;

    @Override
    public boolean addSensitiveWordsType(SensitiveWordsType sensitiveWordsType) {
        return save(sensitiveWordsType);
    }

    @Override
    public boolean removeById(Integer id) {
        return removeByIds(java.util.Collections.singletonList(id));
    }

    @Override
    public boolean removeByIds(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        return sensitiveWordsTypeMapper.removeByIds(ids);
    }

    @Override
    public List<SensitiveWordsType> listAll() {
        return sensitiveWordsTypeMapper.listAll();
    }
}
