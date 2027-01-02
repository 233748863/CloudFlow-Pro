package com.cloudflow.hr.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;

/**
 * HR 统一工作流实例绑定与回调状态条件更新 Mapper。
 * 全部 SQL 归位至 HrWorkflowBindingMapper.xml，采用强类型按表绑定更新。
 */
@Mapper
public interface HrWorkflowBindingMapper {

    int bindLifecycleInstance(@Param("tenantId") Long tenantId,
                              @Param("id") Long id,
                              @Param("expectedToken") String expectedToken,
                              @Param("instanceId") String instanceId,
                              @Param("updateTime") LocalDateTime updateTime);

    int bindRecruitmentInstance(@Param("tenantId") Long tenantId,
                                @Param("id") Long id,
                                @Param("expectedToken") String expectedToken,
                                @Param("instanceId") String instanceId,
                                @Param("updateTime") LocalDateTime updateTime);

    int bindOfferInstance(@Param("tenantId") Long tenantId,
                          @Param("id") Long id,
                          @Param("expectedToken") String expectedToken,
                          @Param("instanceId") String instanceId,
                          @Param("updateTime") LocalDateTime updateTime);

    int bindTimeRequestInstance(@Param("tenantId") Long tenantId,
                                @Param("id") Long id,
                                @Param("expectedToken") String expectedToken,
                                @Param("instanceId") String instanceId,
                                @Param("updateTime") LocalDateTime updateTime);

    int bindCompChangeInstance(@Param("tenantId") Long tenantId,
                               @Param("id") Long id,
                               @Param("expectedToken") String expectedToken,
                               @Param("instanceId") String instanceId,
                               @Param("updateTime") LocalDateTime updateTime);

    int bindPerformancePlanInstance(@Param("tenantId") Long tenantId,
                                    @Param("id") Long id,
                                    @Param("expectedToken") String expectedToken,
                                    @Param("instanceId") String instanceId,
                                    @Param("updateTime") LocalDateTime updateTime);

    int bindPerformanceResultInstance(@Param("tenantId") Long tenantId,
                                      @Param("id") Long id,
                                      @Param("expectedToken") String expectedToken,
                                      @Param("instanceId") String instanceId,
                                      @Param("updateTime") LocalDateTime updateTime);

    int bindCertificateInstance(@Param("tenantId") Long tenantId,
                                @Param("id") Long id,
                                @Param("expectedToken") String expectedToken,
                                @Param("instanceId") String instanceId,
                                @Param("updateTime") LocalDateTime updateTime);

    int bindContractSignInstance(@Param("tenantId") Long tenantId,
                                 @Param("id") Long id,
                                 @Param("expectedToken") String expectedToken,
                                 @Param("instanceId") String instanceId,
                                 @Param("updateTime") LocalDateTime updateTime);

    int bindTrainingEnrollmentInstance(@Param("tenantId") Long tenantId,
                                       @Param("id") Long id,
                                       @Param("expectedToken") String expectedToken,
                                       @Param("instanceId") String instanceId,
                                       @Param("updateTime") LocalDateTime updateTime);

    int bindTalentReviewInstance(@Param("tenantId") Long tenantId,
                                 @Param("id") Long id,
                                 @Param("expectedToken") String expectedToken,
                                 @Param("instanceId") String instanceId,
                                 @Param("updateTime") LocalDateTime updateTime);

    int bindTalentSuccessionInstance(@Param("tenantId") Long tenantId,
                                     @Param("id") Long id,
                                     @Param("expectedToken") String expectedToken,
                                     @Param("instanceId") String instanceId,
                                     @Param("updateTime") LocalDateTime updateTime);

    int bindBenefitRequestInstance(@Param("tenantId") Long tenantId,
                                   @Param("id") Long id,
                                   @Param("expectedToken") String expectedToken,
                                   @Param("instanceId") String instanceId,
                                   @Param("updateTime") LocalDateTime updateTime);

    int bindMallOrderInstance(@Param("tenantId") Long tenantId,
                              @Param("id") Long id,
                              @Param("expectedToken") String expectedToken,
                              @Param("instanceId") String instanceId,
                              @Param("updateTime") LocalDateTime updateTime);

    int bindWorkInjuryInstance(@Param("tenantId") Long tenantId,
                               @Param("id") Long id,
                               @Param("expectedToken") String expectedToken,
                               @Param("instanceId") String instanceId,
                               @Param("updateTime") LocalDateTime updateTime);

    int bindLaborDisputeInstance(@Param("tenantId") Long tenantId,
                                 @Param("id") Long id,
                                 @Param("expectedToken") String expectedToken,
                                 @Param("instanceId") String instanceId,
                                 @Param("updateTime") LocalDateTime updateTime);

    int bindAttendanceAppealInstance(@Param("tenantId") Long tenantId,
                                     @Param("id") Long id,
                                     @Param("expectedToken") String expectedToken,
                                     @Param("instanceId") String instanceId,
                                     @Param("updateTime") LocalDateTime updateTime);

    int bindPayrollCorrectionInstance(@Param("tenantId") Long tenantId,
                                      @Param("id") Long id,
                                      @Param("expectedToken") String expectedToken,
                                      @Param("instanceId") String instanceId,
                                      @Param("updateTime") LocalDateTime updateTime);

    int bindPayrollBatchInstance(@Param("tenantId") Long tenantId,
                                 @Param("id") Long id,
                                 @Param("expectedToken") String expectedToken,
                                 @Param("instanceId") String instanceId,
                                 @Param("updateTime") LocalDateTime updateTime);

    int updateLifecycleStatusByCallback(@Param("tenantId") Long tenantId,
                                        @Param("id") Long id,
                                        @Param("instanceId") String instanceId,
                                        @Param("allowedStatuses") Collection<String> allowedStatuses,
                                        @Param("targetStatus") String targetStatus,
                                        @Param("updateBy") String updateBy,
                                        @Param("updateTime") LocalDateTime updateTime);

    int updateRecruitmentStatusByCallback(@Param("tenantId") Long tenantId,
                                          @Param("id") Long id,
                                          @Param("instanceId") String instanceId,
                                          @Param("allowedStatuses") Collection<String> allowedStatuses,
                                          @Param("targetStatus") String targetStatus,
                                          @Param("updateBy") String updateBy,
                                          @Param("updateTime") LocalDateTime updateTime);

    int updateOfferStatusByCallback(@Param("tenantId") Long tenantId,
                                    @Param("id") Long id,
                                    @Param("instanceId") String instanceId,
                                    @Param("allowedStatuses") Collection<String> allowedStatuses,
                                    @Param("targetStatus") String targetStatus,
                                    @Param("updateBy") String updateBy,
                                    @Param("updateTime") LocalDateTime updateTime);

    int updateTimeRequestStatusByCallback(@Param("tenantId") Long tenantId,
                                          @Param("id") Long id,
                                          @Param("instanceId") String instanceId,
                                          @Param("allowedStatuses") Collection<String> allowedStatuses,
                                          @Param("targetStatus") String targetStatus,
                                          @Param("updateBy") String updateBy,
                                          @Param("updateTime") LocalDateTime updateTime);

    int updateCompChangeStatusByCallback(@Param("tenantId") Long tenantId,
                                         @Param("id") Long id,
                                         @Param("instanceId") String instanceId,
                                         @Param("allowedStatuses") Collection<String> allowedStatuses,
                                         @Param("targetStatus") String targetStatus,
                                         @Param("updateBy") String updateBy,
                                         @Param("updateTime") LocalDateTime updateTime);

    int updatePerformancePlanStatusByCallback(@Param("tenantId") Long tenantId,
                                              @Param("id") Long id,
                                              @Param("instanceId") String instanceId,
                                              @Param("allowedStatuses") Collection<String> allowedStatuses,
                                              @Param("targetStatus") String targetStatus,
                                              @Param("updateBy") String updateBy,
                                              @Param("updateTime") LocalDateTime updateTime);

    int updatePerformanceResultStatusByCallback(@Param("tenantId") Long tenantId,
                                                @Param("id") Long id,
                                                @Param("instanceId") String instanceId,
                                                @Param("allowedStatuses") Collection<String> allowedStatuses,
                                                @Param("targetStatus") String targetStatus,
                                                @Param("updateBy") String updateBy,
                                                @Param("updateTime") LocalDateTime updateTime);

    int updateCertificateStatusByCallback(@Param("tenantId") Long tenantId,
                                          @Param("id") Long id,
                                          @Param("instanceId") String instanceId,
                                          @Param("allowedStatuses") Collection<String> allowedStatuses,
                                          @Param("targetStatus") String targetStatus,
                                          @Param("updateBy") String updateBy,
                                          @Param("updateTime") LocalDateTime updateTime);

    int updateContractSignStatusByCallback(@Param("tenantId") Long tenantId,
                                           @Param("id") Long id,
                                           @Param("instanceId") String instanceId,
                                           @Param("allowedStatuses") Collection<String> allowedStatuses,
                                           @Param("targetStatus") String targetStatus,
                                           @Param("updateBy") String updateBy,
                                           @Param("updateTime") LocalDateTime updateTime);

    int updateTrainingEnrollmentStatusByCallback(@Param("tenantId") Long tenantId,
                                                 @Param("id") Long id,
                                                 @Param("instanceId") String instanceId,
                                                 @Param("allowedStatuses") Collection<String> allowedStatuses,
                                                 @Param("targetStatus") String targetStatus,
                                                 @Param("updateBy") String updateBy,
                                                 @Param("updateTime") LocalDateTime updateTime);

    int updateTalentReviewStatusByCallback(@Param("tenantId") Long tenantId,
                                           @Param("id") Long id,
                                           @Param("instanceId") String instanceId,
                                           @Param("allowedStatuses") Collection<String> allowedStatuses,
                                           @Param("targetStatus") String targetStatus,
                                           @Param("updateBy") String updateBy,
                                           @Param("updateTime") LocalDateTime updateTime);

    int updateTalentSuccessionStatusByCallback(@Param("tenantId") Long tenantId,
                                               @Param("id") Long id,
                                               @Param("instanceId") String instanceId,
                                               @Param("allowedStatuses") Collection<String> allowedStatuses,
                                               @Param("targetStatus") String targetStatus,
                                               @Param("updateBy") String updateBy,
                                               @Param("updateTime") LocalDateTime updateTime);

    int updateBenefitRequestStatusByCallback(@Param("tenantId") Long tenantId,
                                             @Param("id") Long id,
                                             @Param("instanceId") String instanceId,
                                             @Param("allowedStatuses") Collection<String> allowedStatuses,
                                             @Param("targetStatus") String targetStatus,
                                             @Param("updateBy") String updateBy,
                                             @Param("updateTime") LocalDateTime updateTime);

    int updateMallOrderStatusByCallback(@Param("tenantId") Long tenantId,
                                        @Param("id") Long id,
                                        @Param("instanceId") String instanceId,
                                        @Param("allowedStatuses") Collection<String> allowedStatuses,
                                        @Param("targetStatus") String targetStatus,
                                        @Param("updateBy") String updateBy,
                                        @Param("updateTime") LocalDateTime updateTime);

    int updateWorkInjuryStatusByCallback(@Param("tenantId") Long tenantId,
                                         @Param("id") Long id,
                                         @Param("instanceId") String instanceId,
                                         @Param("allowedStatuses") Collection<String> allowedStatuses,
                                         @Param("targetStatus") String targetStatus,
                                         @Param("updateBy") String updateBy,
                                         @Param("updateTime") LocalDateTime updateTime);

    int updateLaborDisputeStatusByCallback(@Param("tenantId") Long tenantId,
                                           @Param("id") Long id,
                                           @Param("instanceId") String instanceId,
                                           @Param("allowedStatuses") Collection<String> allowedStatuses,
                                           @Param("targetStatus") String targetStatus,
                                           @Param("updateBy") String updateBy,
                                           @Param("updateTime") LocalDateTime updateTime);

    int updateAttendanceAppealStatusByCallback(@Param("tenantId") Long tenantId,
                                               @Param("id") Long id,
                                               @Param("instanceId") String instanceId,
                                               @Param("allowedStatuses") Collection<String> allowedStatuses,
                                               @Param("targetStatus") String targetStatus,
                                               @Param("updateBy") String updateBy,
                                               @Param("updateTime") LocalDateTime updateTime);

    int updatePayrollCorrectionStatusByCallback(@Param("tenantId") Long tenantId,
                                                @Param("id") Long id,
                                                @Param("instanceId") String instanceId,
                                                @Param("allowedStatuses") Collection<String> allowedStatuses,
                                                @Param("targetStatus") String targetStatus,
                                                @Param("updateBy") String updateBy,
                                                @Param("updateTime") LocalDateTime updateTime);

    int updatePayrollBatchStatusByCallback(@Param("tenantId") Long tenantId,
                                           @Param("id") Long id,
                                           @Param("instanceId") String instanceId,
                                           @Param("allowedStatuses") Collection<String> allowedStatuses,
                                           @Param("targetStatus") String targetStatus,
                                           @Param("updateBy") String updateBy,
                                           @Param("updateTime") LocalDateTime updateTime);
}
