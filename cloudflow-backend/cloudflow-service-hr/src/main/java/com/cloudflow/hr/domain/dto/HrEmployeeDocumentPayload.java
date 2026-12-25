package com.cloudflow.hr.domain.dto;

import com.cloudflow.common.encrypt.annotation.EncryptField;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class HrEmployeeDocumentPayload {

    private Long id;

    private Long tenantId;
    private Long employeeId;
    private String documentType;

    @EncryptField
    private String documentNo;

    private LocalDate issueDate;
    private LocalDate expiryDate;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer deleted;

    private List<String> attachmentUrls;
}
