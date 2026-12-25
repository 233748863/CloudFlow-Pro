package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaSealRenewal;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;

/**
 * 印章续期申请请求/查询参数
 */
@Data
public class SealRenewalRequest {

    private Long id;
    private String renewalNo;
    private Long sealId;
    private String sealName;
    private String sealNo;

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

    public OaSealRenewal toEntity() {
        OaSealRenewal entity = new OaSealRenewal();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
