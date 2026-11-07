package com.agent.common.enums;

/**
 * @Author LiYuanYuan
 * @Description: 工作年限枚举
 * @Version 1.0
 */
public enum WorkYearEnum {

    ONE_YEAR(1, "1年"),
    THREE_YEARS(3, "3年"),
    FIVE_YEARS(5, "5年"),
    EIGHT_YEARS(8, "8年"),
    TEN_YEARS(10, "10年"),
    OVER_TEN_YEARS(10, "10年以上")
    ;

    private final int workYears;
    private final String desc;

    WorkYearEnum(int workYears, String desc) {
        this.workYears = workYears;
        this.desc = desc;
    }

    /**
     * 获取工作年限评分
     * @return 工作年限评分
     */
    public static int getWorkYearsScore(int workYears) {
        int score = 0;
        if (workYears <= 1 ) {
            score = 10;
        }else if (workYears <= 3) {
            score = 30;
        }else if (workYears <= 5) {
            score = 50;
        }else if (workYears <= 8) {
            score = 80;
        }else if (workYears <= 10) {
            score = 90;
        }else if (workYears > 10) {
            score = 100;
        }
        return score;
    }

}
