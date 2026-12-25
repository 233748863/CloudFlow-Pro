package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrTrainingRecovery;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface HrTrainingRecoveryMapper extends BaseMapper<HrTrainingRecovery> {
    Page<HrTrainingRecovery> selectScopedPage(Page<HrTrainingRecovery> page,
                                              @Param("tenantId") Long tenantId,
                                              @Param("employeeIds") List<Long> employeeIds,
                                              @Param("enrollmentId") Long enrollmentId,
                                              @Param("status") String status);
    Long lock(@Param("tenantId") Long tenantId, @Param("identifier") Long identifier);
    Long lockEnrollment(@Param("tenantId") Long tenantId, @Param("identifier") Long identifier);
    Source source(@Param("tenantId") Long tenantId, @Param("identifier") Long identifier);
    List<Source> sources(@Param("tenantId") Long tenantId, @Param("employeeIds") List<Long> employeeIds);
    int stageAgreement(@Param("tenantId") Long tenantId, @Param("fileId") Long fileId,
            @Param("enrollmentId") Long enrollmentId, @Param("hash") String hash, @Param("uploader") String uploader);
    AgreementFile agreement(@Param("tenantId") Long tenantId, @Param("fileId") Long fileId);
    AgreementFile readAgreement(@Param("tenantId") Long tenantId, @Param("fileId") Long fileId);
    Long stagedAgreement(@Param("tenantId") Long tenantId, @Param("enrollmentId") Long enrollmentId,
            @Param("hash") String hash, @Param("uploader") String uploader);
    Long assessedAgreement(@Param("tenantId") Long tenantId, @Param("enrollmentId") Long enrollmentId, @Param("hash") String hash);
    int bindAgreement(@Param("tenantId") Long tenantId, @Param("fileId") Long fileId,
            @Param("enrollmentId") Long enrollmentId, @Param("recoveryId") Long recoveryId, @Param("uploader") String uploader);
    int updateDraft(@Param("record") HrTrainingRecovery record, @Param("expectedVersion") Integer expectedVersion);
    int revertClearedForSettlement(@Param("tenantId") Long tenantId,
                                   @Param("recoveryId") Long recoveryId,
                                   @Param("employeeId") Long employeeId,
                                   @Param("settlementId") Long settlementId,
                                   @Param("expectedVersion") Integer expectedVersion,
                                   @Param("restoredCollectedAmount") java.math.BigDecimal restoredCollectedAmount,
                                   @Param("updateBy") String updateBy,
                                   @Param("updateTime") java.time.LocalDateTime updateTime);

    record Source(Long enrollmentId, Long employeeId, String employeeName, Long sessionId, String sessionNo,
            String courseName, String status, Integer version) { }
    record AgreementFile(Long fileId, String fileName, Long fileSize, String fileHash, String bizType, Long bizId, String createBy) { }
}
