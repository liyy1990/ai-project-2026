package com.agent.common.enums;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
public enum EducationEnum {
    JUNIOR_COLLEGE("大专/专科", "大专学历", 50),
    COLLEGE("大学/本科", "大学学历", 70),
    POSTGRADUATE("研究生/硕士", "硕士学历", 90),
    PHD("博士生/博士", "博士学历", 100)
    ;

    private final String education;
    private final String desc;
    private final int score;

    EducationEnum(String education, String desc, int score) {
        this.education = education;
        this.desc = desc;
        this.score = score;
    }

    public static int getEducationScore(String education) {
        if (education == null) return 10;

        EducationEnum[] values = EducationEnum.values();
        for (EducationEnum value : values) {
            if (value.education.contains(education)) {
                return value.score;
            }
        }
        return 10;
    }
}
