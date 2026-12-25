package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaLicenseRenewal;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;

/**
 * 证照续期申请请求/查询参数
 */
@Data
public class LicenseRenewalRequest {

    private Long id;
    private String renewalNo;
    private Long licenseId;
    private String licenseName;
    private String licenseNo;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate oldIssueDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate oldExpireDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate newIssueDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate newExpireDate;

    private Long applicantId;
    private String applicantName;
    private Long deptId;
    private String deptName;
    private String renewalReason;
    private String attachmentUrl;
    private String status;
    private Integer version;

    public OaLicenseRenewal toEntity() {
        OaLicenseRenewal entity = new OaLicenseRenewal();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
