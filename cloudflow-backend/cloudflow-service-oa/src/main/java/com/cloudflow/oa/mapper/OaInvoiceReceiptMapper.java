package com.cloudflow.oa.mapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import lombok.Data;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OaInvoiceReceiptMapper {
    @Data
    class Receivable {
        private Long receivableId;
        private Long tenantId;
        private Long customerId;
        private String customerName;
        private Long contractId;
        private String contractNo;
        private String receivableNo;
        private Long invoiceId;
        private Long ownerId;
        private BigDecimal plannedAmount;
        private BigDecimal receivedAmount;
        private LocalDate receivedDate;
        private Integer version;
        private String status;
        private String currency;
    }

    @Data
    class PendingWriteoffCandidate {
        private Long invoiceId;
        private Long writeoffId;
        private BigDecimal writeoffAmount;
    }

    String lockCurrency(@Param("id") Long id, @Param("tenantId") Long tenantId);
    String readCurrency(@Param("id") Long id, @Param("tenantId") Long tenantId);
    List<Long> boundInvoices(@Param("id") Long id, @Param("tenantId") Long tenantId);
    List<PendingWriteoffCandidate> selectPendingWriteoffCandidates(@Param("id") Long id, @Param("tenantId") Long tenantId);
}
