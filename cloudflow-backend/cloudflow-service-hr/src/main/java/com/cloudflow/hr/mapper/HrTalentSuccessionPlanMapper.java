package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrTalentSuccessionPlan;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

public interface HrTalentSuccessionPlanMapper extends BaseMapper<HrTalentSuccessionPlan> {

    IPage<HrTalentSuccessionPlan> selectPlanPage(Page<HrTalentSuccessionPlan> page,
                                                 @Param("tenantId") Long tenantId,
                                                 @Param("keyword") String keyword,
                                                 @Param("status") String status,
                                                 @Param("positionId") Long positionId,
                                                 @Param("incumbentEmployeeId") Long incumbentEmployeeId,
                                                 @Param("keyRoleFlag") Integer keyRoleFlag,
                                                 @Param("riskLevel") String riskLevel,
                                                 @Param("ownerId") Long ownerId);

    int markPublishedAt(@Param("tenantId") Long tenantId,
                        @Param("id") Long id,
                        @Param("publishTime") LocalDateTime publishTime,
                        @Param("updateTime") LocalDateTime updateTime);

    int markInProgressFromDraft(@Param("tenantId") Long tenantId,
                                @Param("id") Long id,
                                @Param("updateTime") LocalDateTime updateTime);

    int bindProcessInstanceIdIfEmpty(@Param("tenantId") Long tenantId,
                                     @Param("id") Long id,
                                     @Param("processInstanceId") String processInstanceId,
                                     @Param("updateTime") LocalDateTime updateTime);
}
