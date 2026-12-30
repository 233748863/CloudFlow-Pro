package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrEmployeeSkill;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface HrEmployeeSkillMapper extends BaseMapper<HrEmployeeSkill> {

    List<HrEmployeeSkill> selectCurrentByEmployeesAndSkills(@Param("tenantId") Long tenantId,
                                                            @Param("employeeIds") List<Long> employeeIds,
                                                            @Param("skillIds") List<Long> skillIds);

    HrEmployeeSkill selectCurrentByEmployeeAndSkill(@Param("tenantId") Long tenantId,
                                                    @Param("employeeId") Long employeeId,
                                                    @Param("skillId") Long skillId);

    List<HrEmployeeSkill> selectByEvidenceSource(@Param("tenantId") Long tenantId,
                                                 @Param("evidenceType") String evidenceType,
                                                 @Param("evidenceBizId") String evidenceBizId);

    List<HrEmployeeSkill> selectCurrentByEmployee(@Param("tenantId") Long tenantId,
                                                  @Param("employeeId") Long employeeId);

    HrEmployeeSkill selectByEmployeeAndEvidenceKey(@Param("tenantId") Long tenantId,
                                                   @Param("employeeId") Long employeeId,
                                                   @Param("evidenceKey") String evidenceKey);

    int updateAssessmentOptimistic(@Param("tenantId") Long tenantId,
                                   @Param("row") HrEmployeeSkill row,
                                   @Param("expectedVersion") Integer expectedVersion,
                                   @Param("updateBy") String updateBy,
                                   @Param("updateTime") LocalDateTime updateTime);
}
