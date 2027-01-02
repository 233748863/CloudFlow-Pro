package com.cloudflow.hr.service;

import com.cloudflow.hr.domain.entity.HrOkrKeyResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HrPhase3OkrLmsTest {

    @Test
    void okrProgressAndWeightedRollupComputeAccurately() {
        assertEquals(new BigDecimal("50.00"),
                HrOkrLmsService.computeKrProgress(BigDecimal.ZERO, new BigDecimal("200"), new BigDecimal("100")));
        assertEquals(new BigDecimal("100.00"),
                HrOkrLmsService.computeKrProgress(BigDecimal.ZERO, new BigDecimal("100"), new BigDecimal("150")));

        HrOkrKeyResult kr1 = new HrOkrKeyResult();
        kr1.setWeightPct(new BigDecimal("60"));
        kr1.setProgressPct(new BigDecimal("100.00"));
        HrOkrKeyResult kr2 = new HrOkrKeyResult();
        kr2.setWeightPct(new BigDecimal("40"));
        kr2.setProgressPct(new BigDecimal("50.00"));
        assertEquals(new BigDecimal("80.00"), HrOkrLmsService.computeWeightedObjectiveProgress(List.of(kr1, kr2)));
    }

    @Test
    void lmsExamGradesCorrectlyAndFlagsTabSwitchCheating() {
        List<HrOkrLmsService.QuizQuestion> quiz = List.of(
                new HrOkrLmsService.QuizQuestion("q1", "劳动合同试用期最长几个月？", List.of("A.3", "B.6"), "B", 50),
                new HrOkrLmsService.QuizQuestion("q2", "未签合同满1个月支付几倍工资？", List.of("A.2", "B.3"), "A", 50)
        );
        HrOkrLmsService.ExamGradeResultVO pass = HrOkrLmsService.gradeQuiz(
                1L, quiz, Map.of("q1", "B", "q2", "A"), 60, 1);
        assertTrue(pass.passed());
        assertFalse(pass.cheatFlagged());
        assertEquals(100, pass.score());

        HrOkrLmsService.ExamGradeResultVO cheat = HrOkrLmsService.gradeQuiz(
                1L, quiz, Map.of("q1", "B", "q2", "A"), 60, 5);
        assertFalse(cheat.passed());
        assertTrue(cheat.cheatFlagged());
        assertEquals(0, cheat.score());
    }
}
