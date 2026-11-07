package com.ai.service;

import com.ai.entity.SensitiveWords;
import com.ai.pojo.dto.SensitiveWordsDto;
import com.ai.pojo.resp.PageResponse;
import com.baomidou.mybatisplus.extension.service.IService;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: 敏感词服务接口
 * @Version 1.0
 */
public interface SensitiveWordsService extends IService<SensitiveWords> {

    /**
     * 新增敏感词
     */
    boolean addSensitiveWords(SensitiveWords sensitiveWords);

    /**
     * 修改敏感词
     */
    boolean updateSensitiveWords(SensitiveWords sensitiveWords);

    /**
     * 单个删除
     */
    boolean removeById(Integer id);

    /**
     * 批量删除
     */
    boolean removeByIds(List<Integer> ids);

    /**
     * 条件分页查询
     */
    PageResponse pageQuery(SensitiveWordsDto dto);
}
