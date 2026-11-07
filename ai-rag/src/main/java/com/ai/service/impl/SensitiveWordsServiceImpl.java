package com.ai.service.impl;

import com.ai.entity.SensitiveWords;
import com.ai.mapper.SensitiveWordsMapper;
import com.ai.pojo.dto.SensitiveWordsDto;
import com.ai.pojo.resp.PageResponse;
import com.ai.service.SensitiveWordsService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: 敏感词服务实现
 * @Version 1.0
 */
@Slf4j
@Service
public class SensitiveWordsServiceImpl extends ServiceImpl<SensitiveWordsMapper, SensitiveWords>
        implements SensitiveWordsService {

    @Autowired
    private SensitiveWordsMapper sensitiveWordsMapper;

    @Override
    public boolean addSensitiveWords(SensitiveWords sensitiveWords) {
        return save(sensitiveWords);
    }

    @Override
    public boolean updateSensitiveWords(SensitiveWords sensitiveWords) {
        return updateById(sensitiveWords);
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
        return sensitiveWordsMapper.removeByIds(ids);
    }

    @Override
    public PageResponse<SensitiveWords> pageQuery(SensitiveWordsDto dto) {
        dto.setPageNum((dto.getPageNum() - 1) * dto.getPageSize());
        int total = sensitiveWordsMapper.selectCount(dto);
        List<SensitiveWords> list = sensitiveWordsMapper.queryList(dto);
        return new PageResponse<>(total, list);
    }
}
