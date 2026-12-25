package com.cloudflow.crm.service.remote;

import com.cloudflow.common.core.domain.R;
import lombok.Data;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@FeignClient(
        name = "cloudflow-service-oa",
        contextId = "crmRemoteOaCrmClient",
        path = "/inner/oa/crm"
)
public interface RemoteOaCrmClient {

    @GetMapping("/contracts/{contractId}")
    R<ContractVO> getContract(@PathVariable("contractId") Long contractId);

    @PostMapping("/contracts/by-ids")
    R<List<ContractVO>> listContractsByIds(@RequestBody List<Long> contractIds);

    @GetMapping("/contracts/by-source")
    R<List<ContractVO>> listContractsBySource(@RequestParam("sourceType") String sourceType,
                                              @RequestParam("sourceId") Long sourceId);

    @GetMapping("/contracts/by-customer/{customerId}")
    R<List<ContractVO>> listContractsByCustomer(@PathVariable("customerId") Long customerId);

    @GetMapping("/invoices/{invoiceId}")
    R<InvoiceVO> getInvoice(@PathVariable("invoiceId") Long invoiceId);

    @GetMapping("/invoices/by-receivable/{receivableId}")
    R<List<InvoiceVO>> listInvoicesByReceivable(@PathVariable("receivableId") Long receivableId);

    @GetMapping("/invoices/by-customer/{customerId}")
    R<List<InvoiceVO>> listInvoicesByCustomer(@PathVariable("customerId") Long customerId);

    @GetMapping("/invoices/writeoffs/{writeoffId}")
    R<WriteoffVO> getWriteoff(@PathVariable("writeoffId") Long writeoffId);

    @GetMapping("/invoices/pending-amount/{receivableId}")
    R<BigDecimal> getPendingInvoiceAmount(@PathVariable("receivableId") Long receivableId);

    @PostMapping("/invoices/create")
    R<Long> createInvoice(@RequestBody InvoiceDraftDTO request);

    @PutMapping("/invoices/{invoiceId}/bind")
    R<Void> bindInvoice(@PathVariable("invoiceId") Long invoiceId,
                        @RequestBody InvoiceBindDTO request);

    @PostMapping("/invoices/{invoiceId}/void")
    R<Void> voidInvoice(@PathVariable("invoiceId") Long invoiceId,
                        @RequestBody InvoiceVoidDTO request);

    @GetMapping("/projects/by-customer/{customerId}")
    R<List<ProjectVO>> listProjectsByCustomer(@PathVariable("customerId") Long customerId);

    @PostMapping("/projects/create")
    R<Long> createProject(@RequestBody ProjectDraftDTO request);

    @PostMapping("/budgets/by-projects")
    R<List<BudgetVO>> listBudgetsByProjects(@RequestBody List<Long> projectIds);

    @PostMapping("/budgets/create")
    R<Void> createBudget(@RequestBody BudgetDraftDTO request);

    @Data
    class ContractVO {
        private Long contractId;
        private Long tenantId;
        private String contractNo;
        private String contractName;
        private Long customerId;
        private String customerName;
        private String counterpartyName;
        private String contractType;
        private String sourceType;
        private Long sourceId;
        private String currency;
        private BigDecimal amount;
        private String status;
        private String riskLevel;
        private Long ownerId;
        private String ownerName;
        private Long deptId;
        private Long projectId;
        private String projectName;
        private String invoiceStatus;
        private String instanceId;
        private LocalDate startDate;
        private LocalDate signDate;
        private LocalDate endDate;
        private Integer signedFlag;
        private Long ourSigneeId;
        private LocalDateTime ourSignTime;
        private String counterpartySignee;
        private LocalDateTime counterpartySignTime;
        private String signedFileUrl;
        private Integer version;
    }

    @Data
    class InvoiceVO {
        private Long invoiceId;
        private String invoiceDirection;
        private String invoiceCode;
        private String invoiceNo;
        private BigDecimal grossAmount;
        private BigDecimal taxAmount;
        private String buyerName;
        private String sellerName;
        private String invoiceType;
        private Long customerId;
        private String customerName;
        private Long contractId;
        private String contractNo;
        private Long receivableId;
        private String status;
        private String externalLinkUrl;
        private Integer version;
    }

    @Data
    class WriteoffVO {
        private Long writeoffId;
        private Long invoiceId;
        private String businessType;
        private Long businessId;
        private BigDecimal amount;
        private String status;
        private LocalDate writeoffDate;
        private LocalDateTime writeoffTime;
    }

    @Data
    class ProjectVO {
        private Long projectId;
        private String projectNo;
        private String projectName;
        private String projectType;
        private Long customerId;
        private String customerName;
        private Long contractId;
        private String contractNo;
        private Long ownerId;
        private String ownerName;
        private Long deptId;
        private String deptName;
        private LocalDate startDate;
        private LocalDate endDate;
        private BigDecimal budgetAmount;
        private BigDecimal actualCostAmount;
        private Integer progress;
        private String priority;
        private String status;
        private String riskLevel;
        private String sourceType;
        private Long sourceId;
        private String sourceName;
    }

    @Data
    class BudgetVO {
        private Long budgetId;
        private String budgetNo;
        private String budgetName;
        private Integer fiscalYear;
        private String periodType;
        private String targetType;
        private Long targetId;
        private String targetName;
        private Long deptId;
        private String deptName;
        private Long projectId;
        private String projectName;
        private Long ownerId;
        private String ownerName;
        private BigDecimal totalAmount;
        private BigDecimal reservedAmount;
        private BigDecimal actualAmount;
        private BigDecimal availableAmount;
        private String status;
        private String thresholdStatus;
    }

    @Data
    class InvoiceDraftDTO {
        private String invoiceDirection;
        private String thirdPartySystem;
        private String externalBillNo;
        private String externalLinkUrl;
        private String invoiceCode;
        private String invoiceNo;
        private String invoiceType;
        private LocalDate invoiceDate;
        private BigDecimal grossAmount;
        private BigDecimal taxAmount;
        private String sellerName;
        private String buyerName;
        private String imageUrl;
        private Long customerId;
        private String customerName;
        private Long contractId;
        private String contractNo;
        private Long receivableId;
        private String remark;
    }

    @Data
    class InvoiceBindDTO {
        private Long receivableId;
        private Long customerId;
        private String customerName;
        private Long contractId;
        private String contractNo;
    }

    @Data
    class InvoiceVoidDTO {
        private String remark;
    }

    @Data
    class ProjectDraftDTO {
        private String projectName;
        private String projectType;
        private Long customerId;
        private String customerName;
        private Long contractId;
        private String contractNo;
        private Long ownerId;
        private String ownerName;
        private Long deptId;
        private String deptName;
        private LocalDate startDate;
        private LocalDate endDate;
        private BigDecimal budgetAmount;
        private String priority;
        private String status;
        private String riskLevel;
        private String sourceType;
        private Long sourceId;
        private String sourceName;
        private String remark;
    }

    @Data
    class BudgetDraftDTO {
        private String budgetName;
        private Integer fiscalYear;
        private String periodType;
        private String targetType;
        private Long targetId;
        private String targetName;
        private Long deptId;
        private String deptName;
        private Long projectId;
        private String projectName;
        private Long ownerId;
        private String ownerName;
        private BigDecimal totalAmount;
        private String remark;
        private List<BudgetLineDTO> lines;
    }

    @Data
    class BudgetLineDTO {
        private String subjectCode;
        private String subjectName;
        private BigDecimal amount;
    }
}
