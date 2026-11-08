package com.ai.utils;

import com.huaban.analysis.jieba.JiebaSegmenter;
import com.huaban.analysis.jieba.SegToken;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 中文分词工具（基于 jieba-analysis）。
 * <p>
 * 内置常用停用词表，过滤单字和无意义词，输出用于热门词统计的关键词列表。
 */
public class WordSegmenter {

    private static final JiebaSegmenter SEGMENTER = new JiebaSegmenter();

    /** 内置停用词表（常见无意义词 + 单字） */
    private static final Set<String> STOP_WORDS = new HashSet<>(Arrays.asList(
            // 常见助词/介词/连词
            "的", "了", "是", "在", "我", "有", "和", "就", "不", "人", "都", "一",
            "一个", "上", "也", "很", "到", "说", "要", "去", "你", "会", "着", "没有",
            "看", "好", "自己", "这", "那", "这个", "那个", "什么", "怎么", "如何", "为什么",
            "哪", "哪里", "可以", "能", "能够", "把", "被", "让", "给", "对", "从", "向",
            "与", "及", "或", "但", "如果", "因为", "所以", "虽然", "但是", "而且", "并",
            "并且", "或者", "还是", "不是", "没", "吗", "呢", "吧", "啊", "哦", "嗯",
            "哈", "呀", "啦", "嘛", "么", "得", "地", "之", "其", "此", "该", "这些",
            "那些", "我们", "你们", "他们", "她们", "它们", "大家", "别人", "人家", "怎样",
            "怎么样", "什么样", "多会儿", "多少", "几", "哪", "哪个", "哪些", "哪儿",
            "这边", "那边", "这里", "那里", "此时", "此刻", "现在", "以前", "以后", "之前",
            "之后", "然后", "接着", "最后", "首先", "其次", "总之", "总的来说", "一般",
            "可能", "也许", "大概", "应该", "必须", "一定", "肯定", "确实", "真的",
            "请", "请问", "麻烦", "谢谢", "感谢", "你好", "您好", "hi", "hello"
    ));

    private WordSegmenter() {
    }

    /**
     * 对文本分词，返回过滤停用词、单字后的关键词列表。
     *
     * @param text 待分词文本
     * @return 关键词列表（已去重停用词与单字，保留重复以便计数）
     */
    public static List<String> segment(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        List<SegToken> tokens = SEGMENTER.process(text, JiebaSegmenter.SegMode.SEARCH);
        return tokens.stream()
                .map(t -> t.word.trim())
                .filter(w -> w.length() >= 2)          // 过滤单字
                .filter(w -> !STOP_WORDS.contains(w))  // 过滤停用词
                .filter(w -> w.matches("[\\u4e00-\\u9fa5A-Za-z0-9]+")) // 仅保留中文/英文/数字
                .collect(Collectors.toList());
    }
}
