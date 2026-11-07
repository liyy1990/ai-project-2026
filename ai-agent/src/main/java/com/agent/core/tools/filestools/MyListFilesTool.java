package com.agent.core.tools.filestools;

import com.agent.common.utils.AliyunEscUtil;
import com.ai.utils.BusinessException;
import com.alibaba.fastjson.JSONObject;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * @Author LiYuanYuan
 * @Description: 展示文件列表工具
 * @Version 1.0
 */
@Component
public class MyListFilesTool {

    private final AliyunEscUtil aliyunEscUtil;

    @Autowired
    public MyListFilesTool(AliyunEscUtil aliyunEscUtil) {
        this.aliyunEscUtil = aliyunEscUtil;
    }

    /**
     *  列出指定目录下的所有文件和文件夹
     * @param path
     * @return
     */
    @Tool(description = "列出指定目录下的所有文件和文件夹。在执行读取或删除操作前，先使用此工具确认文件是否存在")
    public String list_files(@ToolParam(description = "文件的绝对路径") String path) {
        try {
            java.util.List<String> listFiles = aliyunEscUtil.listFiles(path);
            if (listFiles.isEmpty()) {
                return "目录为空，没有任何文件或文件夹。";
            }
            return JSONObject.toJSONString(listFiles);
        } catch (BusinessException e) {
            return "错误：读取目录失败 - " + e.getMessage();
        }
    }

}
