package com.agent.core.tools.filestools;

import com.agent.common.utils.AliyunEscUtil;
import com.ai.utils.BusinessException;
import com.alibaba.fastjson.JSONObject;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: 删除文件工具
 * @Version 1.0
 */
@Component
public class DeleteFileTool {

    public static final String DESCRIPTION = "删除指定路径的文件。这是一个危险操作，需要人工确认。";
    private static final List<String> IMPORTANT_FILES = List.of(".bashrc", ".bash_profile", ".bashrc", ".bash_profile");

    private final AliyunEscUtil aliyunEscUtil;

    @Autowired
    public DeleteFileTool(AliyunEscUtil aliyunEscUtil) {
        this.aliyunEscUtil = aliyunEscUtil;
    }

    @Tool(description = DESCRIPTION)
    public String delete_file(@ToolParam(description = "要删除的文件的绝对路径") String file_path) {

        try {
            String fileType = file_path.split("\\.")[1];
            if (IMPORTANT_FILES.contains(fileType)) {
                return "安全拦截：不允许删除重要系统/配置文件 - " + file_path;
            }
            aliyunEscUtil.deleteFile(file_path);
        }catch (BusinessException e){
            return e.getMessage();
        }
        return "删除成功"+ JSONObject.toJSONString(file_path);
    }
}
