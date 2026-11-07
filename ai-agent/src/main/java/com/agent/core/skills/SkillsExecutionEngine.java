package com.agent.core.skills;

import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.Engine;
import org.graalvm.polyglot.HostAccess;
import org.graalvm.polyglot.Value;
import org.springframework.stereotype.Component;

/**
 * @Author LiYuanYuan
 * @Description: 技能执行引擎 ，负责根据用户输入调用注册的技能
 * @Version 1.0
 */
@Component
public class SkillsExecutionEngine {

    /**
     * 初始化引擎, 禁用解释器模式, 启用编译模式
     * 开启代码代码缓存，提高执行效率
     */
    private static final Engine startEngine = Engine.newBuilder()
            .option("engine.WarnInterpreterOnly", "false")
            .build();

    /**
     * 执行 Python 脚本
     *
     * @param scriptContent 要执行的 Python 脚本内容
     * @param paramsJson    传递给 Python 脚本的参数 JSON 字符串
     * @return 脚本执行结果
     */
    public String executePython(String scriptContent, String paramsJson) {
        try (Context context = Context.newBuilder("python")
                .engine(startEngine)                // 使用初始化的引擎
                .allowHostAccess(HostAccess.SCOPED) // 限制对主机的访问，只允许访问当前上下文中的变量
                .allowNativeAccess(false)   // 禁用对本地方法的访问，防止执行危险操作
                .allowIO(false)             // 禁用对 I/O 操作的访问，防止执行危险操作
                .build()
        ) {
            // 绑定参数到 Python 上下文
            Value bindings = context.getBindings("python");
            bindings.putMember("params", paramsJson);

            Value result = context.eval("python", scriptContent);
            // 字符串直接返回
            if (result.isString()) {
                return result.asString();
            }
            // null 返回 null
            if (result.isNull()) {
                return null;
            }
            // 复杂对象（dict/list/int/float/bool 等）序列化为 JSON 字符串
            bindings.putMember("__result__", result);
            String serializer = """
                    import json
                    try:
                        json.dumps(__result__)
                    except (TypeError, ValueError):
                        str(__result__)""";
            return context.eval("python", serializer).asString();
        } catch (Exception e) {
            return "执行 Python 脚本失败：" + e.getMessage();
        }

    }
}
