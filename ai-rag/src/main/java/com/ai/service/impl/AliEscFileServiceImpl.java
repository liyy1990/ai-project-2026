package com.ai.service.impl;

import com.ai.entity.AliEscFile;
import com.ai.enums.ErrorTypeEnum;
import com.ai.mapper.AliEscFileMapper;
import com.ai.pojo.dto.AliEscFileDto;
import com.ai.pojo.resp.PageResponse;
import com.ai.service.AliEscFileService;
import com.ai.utils.AliyunEscUtil;
import com.ai.utils.BusinessException;
import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: 阿里云ESC文件服务实现
 * @Version 1.0
 */
@Slf4j
@Service
public class AliEscFileServiceImpl extends ServiceImpl<AliEscFileMapper, AliEscFile>
        implements AliEscFileService {

    @Autowired
    private AliEscFileMapper aliEscFileMapper;

    @Autowired
    private AliyunEscUtil aliyunEscUtil;

    @Autowired
    private VectorStore vectorStore;


    @Override
    public PageResponse<AliEscFile> pageQuery(AliEscFileDto dto) {
        AliEscFile entity = new AliEscFile();
        BeanUtils.copyProperties(dto, entity);
        dto.setPageNum((dto.getPageNum() - 1) * dto.getPageSize());
        int total = aliEscFileMapper.selectCount(dto);
        List<AliEscFile> list = aliEscFileMapper.queryList(dto);
//        list.forEach(escFile -> {
//            String fileName = escFile.getFileName().split("\\.")[0];
//            String extension = escFile.getFileName().split("\\.")[1];
//            escFile.setFileName(fileName + escFile.getVersion() + "." + extension);
//        });
        return new PageResponse<>(total, list);
    }

    @Override
    public boolean removeByIds(List<Integer> ids) {
        return aliEscFileMapper.removeByIds(ids);
    }

    @Override
    public void downloadFiles(List<Long> ids) {
        List<AliEscFile> escFiles = aliEscFileMapper.selectBatchIds(ids);
        if (ids.isEmpty()) {
            throw new BusinessException(ErrorTypeEnum.PARAMS_ERROR, "请选择文件");
        }
        for (AliEscFile escFile : escFiles){
            String url = escFile.getUrl();
            try {
                aliyunEscUtil.download(url);
            } catch (Exception e) {
                log.error("文件{}下载失败", escFile.getFileName(), e);
            }

        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer removeFiles(List<Integer> ids) {
        List<AliEscFile> escFiles = aliEscFileMapper.selectBatchIds(ids);
        if (escFiles.isEmpty()) {
            throw new BusinessException(ErrorTypeEnum.PARAMS_ERROR, "请选择文件");
        }

        //1、删除数据库中的记录
        boolean b = aliEscFileMapper.removeByIds(ids);
        if (!b) {
            throw new BusinessException(ErrorTypeEnum.DELETE_ERROR);
        }
        // 2、删除向量文本
        for (AliEscFile escFile : escFiles) {
            List<String> vectorIds = JSON.parseArray(escFile.getVectorIds(), String.class);
            vectorStore.delete(vectorIds);
            log.info("删除向量文本成功", vectorIds);
            aliyunEscUtil.delete(escFile.getUrl());
        }

        return escFiles.size();
    }

    @Override
    public Integer selectCountByFileName(String filename) {
        return aliEscFileMapper.selectCountByFileName(filename);
    }
}
