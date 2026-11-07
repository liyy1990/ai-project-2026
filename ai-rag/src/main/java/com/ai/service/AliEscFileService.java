package com.ai.service;

import com.ai.entity.AliEscFile;
import com.ai.pojo.dto.AliEscFileDto;
import com.ai.pojo.resp.PageResponse;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: 阿里云ESC文件服务接口
 * @Version 1.0
 */
public interface AliEscFileService extends IService<AliEscFile> {

    PageResponse<AliEscFile> pageQuery(AliEscFileDto dto);

    boolean removeByIds(List<Integer> ids);

    void downloadFiles(List<Long> ids);

    Integer removeFiles(List<Integer> ids);

    Integer selectCountByFileName(String filename);
}
