package com.cloudflow.hr.mapper;

import com.cloudflow.hr.domain.entity.HrLmsCourse;
import com.cloudflow.hr.domain.entity.HrLmsEnrollment;
import com.cloudflow.hr.domain.entity.HrOkrKeyResult;
import com.cloudflow.hr.domain.entity.HrOkrObjective;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface HrOkrLmsMapper {

    List<HrOkrObjective> selectObjectives(
            @Param("tenantId") Long tenantId,
            @Param("cycleName") String cycleName,
            @Param("levelType") String levelType);

    HrOkrObjective selectObjectiveById(@Param("tenantId") Long tenantId, @Param("objectiveId") Long objectiveId);

    int insertObjective(HrOkrObjective objective);

    int updateObjectiveProgress(
            @Param("tenantId") Long tenantId,
            @Param("objectiveId") Long objectiveId,
            @Param("progressPct") BigDecimal progressPct,
            @Param("confidenceScore") Integer confidenceScore,
            @Param("status") String status,
            @Param("updateBy") String updateBy,
            @Param("updateTime") LocalDateTime updateTime);

    List<HrOkrKeyResult> selectKeyResultsByObjectiveIds(
            @Param("tenantId") Long tenantId,
            @Param("objectiveIds") List<Long> objectiveIds);

    HrOkrKeyResult selectKeyResultById(@Param("tenantId") Long tenantId, @Param("krId") Long krId);

    int insertKeyResult(HrOkrKeyResult kr);

    int updateKeyResultCheckin(
            @Param("tenantId") Long tenantId,
            @Param("krId") Long krId,
            @Param("currentValue") BigDecimal currentValue,
            @Param("progressPct") BigDecimal progressPct,
            @Param("checkinNote") String checkinNote,
            @Param("checkinTime") LocalDateTime checkinTime,
            @Param("updateBy") String updateBy);

    List<HrLmsCourse> selectCourses(
            @Param("tenantId") Long tenantId,
            @Param("category") String category,
            @Param("status") String status);

    HrLmsCourse selectCourseById(@Param("tenantId") Long tenantId, @Param("courseId") Long courseId);

    int insertCourse(HrLmsCourse course);

    HrLmsEnrollment selectEnrollment(
            @Param("tenantId") Long tenantId,
            @Param("courseId") Long courseId,
            @Param("employeeId") Long employeeId);

    List<HrLmsEnrollment> selectEnrollmentsByEmployee(
            @Param("tenantId") Long tenantId,
            @Param("employeeId") Long employeeId);

    int insertEnrollment(HrLmsEnrollment enrollment);

    int updateEnrollmentProgress(
            @Param("tenantId") Long tenantId,
            @Param("enrollmentId") Long enrollmentId,
            @Param("progressPct") Integer progressPct,
            @Param("status") String status,
            @Param("updateBy") String updateBy,
            @Param("updateTime") LocalDateTime updateTime);

    int updateEnrollmentExamResult(
            @Param("tenantId") Long tenantId,
            @Param("enrollmentId") Long enrollmentId,
            @Param("examScore") Integer examScore,
            @Param("passedFlag") Integer passedFlag,
            @Param("attemptCount") Integer attemptCount,
            @Param("tabSwitchCount") Integer tabSwitchCount,
            @Param("status") String status,
            @Param("completedTime") LocalDateTime completedTime,
            @Param("updateBy") String updateBy,
            @Param("updateTime") LocalDateTime updateTime);
}
