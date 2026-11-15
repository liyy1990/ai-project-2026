package com.ai.aspect;

import com.ai.enums.OperateTypeEnum;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Locale;

/**
 * 操作日志类型解析器：按注解显式声明 > 路径关键字 > 请求方式 的优先级判定，
 * 三个业务模块（ai-rag / ai-agent / ai-finance）共用同一套规则，保证日志分类口径一致。
 */
public final class OperateTypeResolver {

    /** 查询类关键字：只读接口，默认不落库 */
    private static final String[] QUERY_KEYWORDS = {
            "pagelist", "pagequery", "list", "query", "detail", "status", "get", "info",
            "count", "preview", "download", "history", "statistics"
    };

    /** 编辑类关键字：新增、删除、修改等写操作 */
    private static final String[] EDIT_KEYWORDS = {
            "add", "save", "update", "delete", "del", "remove", "upload", "batch", "create",
            "register", "login", "logout", "reset", "clean", "change", "import", "edit", "modify"
    };

    /** 模型访问类关键字：大模型、Agent、RAG、工具链调用 */
    private static final String[] MODEL_KEYWORDS = {
            "chat", "stream", "sse", "agent", "react", "sql", "recruitment", "travel",
            "assistant", "rag", "rewrite", "generate", "embedding", "mcp", "tool"
    };

    private OperateTypeResolver() {
    }

    /**
     * 解析操作类型
     *
     * @param anno 方法上的日志注解，可为空
     * @return 操作类型，AUTO 表示无法判定
     */
    public static OperateTypeEnum resolve(LoggerRecord anno) {
        if (anno != null && anno.type() != OperateTypeEnum.AUTO) {
            return anno.type();
        }
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return OperateTypeEnum.AUTO;
        }
        HttpServletRequest request = attributes.getRequest();
        String path = request.getRequestURI() == null ? "" : request.getRequestURI().toLowerCase(Locale.ROOT);
        String httpMethod = request.getMethod() == null ? "" : request.getMethod().toUpperCase(Locale.ROOT);

        if (containsAny(path, QUERY_KEYWORDS)) {
            return OperateTypeEnum.QUERY;
        }
        if (containsAny(path, EDIT_KEYWORDS)) {
            return OperateTypeEnum.EDIT;
        }
        if (containsAny(path, MODEL_KEYWORDS)) {
            return OperateTypeEnum.MODEL;
        }
        // 兜底：GET 视为查询，其余写操作按编辑类记录
        return "GET".equals(httpMethod) ? OperateTypeEnum.QUERY : OperateTypeEnum.EDIT;
    }

    private static boolean containsAny(String path, String[] keywords) {
        for (String keyword : keywords) {
            if (path.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
