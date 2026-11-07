package com.agent.recruitment;

import com.agent.common.enums.WorkYearEnum;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */

@Slf4j
@SpringBootTest
public class HrRecruitmentTest {

    @Test
    public void testHrRecruitmentWorkflow() {
        int workYearsScore = WorkYearEnum.getWorkYearsScore(10);
    }

}
