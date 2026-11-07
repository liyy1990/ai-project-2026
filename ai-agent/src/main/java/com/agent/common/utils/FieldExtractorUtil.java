package com.agent.common.utils;

import jdk.jfr.Description;
import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @Author LiYuanYuan
 * @Description: 实体类字段信息提取工具类
 * @Version 1.0
 */
@Slf4j
public class FieldExtractorUtil {

    /**
     * 字段信息 DTO，封装单个字段的元数据与值。
     */
    @Data
    @Builder
    public static class FieldInfo {
        /** 字段名 */
        private String fieldName;
        /** 字段描述 */
        private String description;
        /** 字段类型 */
        private String type;
        /** 字段值 */
        private Object value;
    }

    private FieldExtractorUtil() {
    }

    /**
     * 提取 实例中所有字段的名称、描述和值。
     * @param obj 实例对象，为 null 时返回空列表
     * @return 字段信息列表，顺序与类中字段声明顺序一致
     */
    public static<T> List<FieldInfo> extractFields(T obj) {
        List<FieldInfo> fieldInfoList = new ArrayList<>();
        if (obj == null) {
            log.warn("对象 为 null，返回空列表");
            return fieldInfoList;
        }

        for (Field field : obj.getClass().getDeclaredFields()) {
            field.setAccessible(true);
            // 获取字段名、描述、类型、值
            String fieldName = field.getName();
            String description = getFieldDescription(field);
            String type = field.getType().getSimpleName();
            Object rawValue;
            try {
                rawValue = field.get(obj);
            } catch (IllegalAccessException e) {
                log.warn("无法访问字段 [{}]：{}", fieldName, e.getMessage());
                rawValue = null;
            }

            Object displayValue = formatValue(rawValue);

            fieldInfoList.add(FieldInfo.builder()
                    .fieldName(fieldName)
                    .description(description)
                    .type(type)
                    .value(displayValue)
                    .build());
        }
        return fieldInfoList;
    }

    /**
     * 将字段信息以 Map 形式返回，key 为字段名，value 为字段值。
     *
     * @param obj 实例对象，为 null 时返回空 Map
     * @return 有序 Map（LinkedHashMap，保持字段声明顺序）
     */
    public static<T> Map<String, Object> toMap(T obj) {
        if (obj == null) {
            return new LinkedHashMap<>();
        }
        // 转换为 Map
        Map<String, Object> map = extractFields(obj).stream()
                .collect(Collectors.toMap(
                        FieldInfo::getFieldName,
                        FieldInfo::getValue,
                        (oldVal, newVal) -> newVal,
                        LinkedHashMap::new));
        return map;
    }

    /**
     * 将所有字段格式化为可读文本，每行格式：字段名 | 描述 | 类型 | 值。
     *
     * @param obj 实例对象，为 null 时返回空字符串
     * @return 格式化文本，null 入参返回空字符串
     */
    public static<T> String formatFields(T obj) {
        List<FieldInfo> fields = extractFields(obj);
        if (fields.isEmpty()) {
            return "";
        }
        // 获取类级别描述
        Description classDesc = obj.getClass().getAnnotation(Description.class);
        String classDescription = classDesc != null ? classDesc.value() : obj.getClass().getSimpleName();

        StringBuilder sb = new StringBuilder();
        sb.append("=== ").append(classDescription).append(" ===\n");

        for (FieldInfo info : fields) {
            sb.append(String.format("字段名: %-20s | 描述: %-20s | 类型: %-12s | 值: %s%n",
                    info.getFieldName(),
                    info.getDescription(),
                    info.getType(),
                    info.getValue()));
        }
        return sb.toString();
    }

    /**
     * 获取字段上的 @Description 注解值，无注解时返回空字符串。
     */
    private static String getFieldDescription(Field field) {
        Description annotation = field.getAnnotation(Description.class);
        return annotation != null ? annotation.value() : "";
    }

    /**
     * 格式化字段值：数组和集合转为可读字符串，其他类型原样返回。
     */
    private static Object formatValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value.getClass().isArray()) {
            // 使用反射统一处理基本类型数组和对象数组，避免 ClassCastException
            int length = Array.getLength(value);
            Object[] boxed = new Object[length];
            for (int i = 0; i < length; i++) {
                boxed[i] = Array.get(value, i);
            }
            return Arrays.toString(boxed);
        }
        if (value instanceof List<?> list) {
            return list.toString();
        }
        return value;
    }

}
