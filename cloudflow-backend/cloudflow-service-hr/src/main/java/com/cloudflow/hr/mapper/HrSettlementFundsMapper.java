package com.cloudflow.hr.mapper;

import com.cloudflow.hr.domain.entity.HrFinalSettlement;
import java.math.BigDecimal;
import org.apache.ibatis.annotations.Param;

public interface HrSettlementFundsMapper {
    int saveFunds(@Param("record") HrFinalSettlement record, @Param("expectedVersion") Integer expectedVersion);
    int close(@Param("record") HrFinalSettlement record, @Param("expectedVersion") Integer expectedVersion);

    record Payment(Long id, Long userId, String payeeName, BigDecimal amount, String status, Integer deleted, String sourceBizType, String sourceBizId) { }
    record ProofFile(Long fileId, String fileName, String fileHash, Long fileSize) { }
}
