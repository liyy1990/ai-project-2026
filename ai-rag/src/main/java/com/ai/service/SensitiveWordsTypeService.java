package com.ai.service;

import com.ai.entity.SensitiveWordsType;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: 敏感词类别服务接口
 * @Version 1.0
 */
public interface SensitiveWordsTypeService extends IService<SensitiveWordsType> {

    /**
     * 新增敏感词类别
     */
    boolean addSensitiveWordsType(SensitiveWordsType sensitiveWordsType);

    /**
     * 单个删除
     */
    boolean removeById(Integer id);

    /**
     * 批量删除
     */
    boolean removeByIds(List<Integer> ids);

    /**
     * 查询全部数据
     */
    List<SensitiveWordsType> listAll();
}
