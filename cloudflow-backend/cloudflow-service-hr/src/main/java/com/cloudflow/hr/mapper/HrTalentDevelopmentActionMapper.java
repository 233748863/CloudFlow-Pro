package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrTalentDevelopmentAction;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface HrTalentDevelopmentActionMapper extends BaseMapper<HrTalentDevelopmentAction> {

    IPage<HrTalentDevelopmentAction> selectActionPage(Page<HrTalentDevelopmentAction> page,
                                                      @Param("tenantId") Long tenantId,
                                                      @Param("employeeId") Long employeeId,
                                                      @Param("sourceReviewId") Long sourceReviewId,
                                                      @Param("sourcePoolId") Long sourcePoolId,
                                                      @Param("actionType") String actionType,
                                                      @Param("status") String status,
                                                      @Param("ownerId") Long ownerId);

    int completeAction(@Param("tenantId") Long tenantId,
                       @Param("id") Long id,
                       @Param("evaluationScore") BigDecimal evaluationScore,
                       @Param("evaluationNotes") String evaluationNotes,
                       @Param("updateBy") String updateBy,
                       @Param("updateTime") LocalDateTime updateTime);
}
