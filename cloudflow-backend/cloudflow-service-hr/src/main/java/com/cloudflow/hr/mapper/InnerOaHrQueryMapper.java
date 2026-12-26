package com.cloudflow.hr.mapper;

import com.cloudflow.hr.domain.vo.InnerOaHrQueryModels;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface InnerOaHrQueryMapper {

    List<String> selectApplicantPositionLevels(@Param("tenantId") Long tenantId, @Param("userId") Long userId);

    List<InnerOaHrQueryModels.EmployeeRefVO> selectActiveEmployees(@Param("tenantId") Long tenantId,
                                                                   @Param("userId") Long userId,
                                                                   @Param("employeeId") Long employeeId);

    InnerOaHrQueryModels.EmployeeRefVO selectEmployeeRecord(@Param("tenantId") Long tenantId,
                                                            @Param("employeeId") Long employeeId);

    long countEmployeeLinksByUser(@Param("tenantId") Long tenantId, @Param("userId") Long userId);

    List<InnerOaHrQueryModels.JobLevelRefVO> selectJobLevels(@Param("tenantId") Long tenantId,
                                                             @Param("id") Long id);

    Long selectAdvanceEmployeeId(@Param("tenantId") Long tenantId, @Param("advanceId") Long advanceId);

    InnerOaHrQueryModels.AdvancePaymentSourceVO selectAdvancePaymentSource(@Param("tenantId") Long tenantId,
                                                                           @Param("advanceId") Long advanceId);

    int countCallbackSideEffect(@Param("tenantId") Long tenantId,
                                @Param("businessType") String businessType,
                                @Param("businessId") Long businessId,
                                @Param("instanceId") String instanceId,
                                @Param("effectKey") String effectKey);

    int countFundableEmployee(@Param("tenantId") Long tenantId, @Param("employeeId") Long employeeId);

    Long selectSettlementEmployeeId(@Param("tenantId") Long tenantId, @Param("settlementId") Long settlementId);

    InnerOaHrQueryModels.SettlementPaymentSourceVO selectSettlementPaymentSource(@Param("tenantId") Long tenantId,
                                                                                 @Param("settlementId") Long settlementId);
}
