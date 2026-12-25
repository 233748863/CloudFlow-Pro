package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaSupplierQualification;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;

/**
 * 供应商资质请求参数
 */
@Data
public class SupplierQualificationRequest {

    private Long qualificationId;
    private Long supplierId;
    private String qualificationType;
    private String certName;
    private String certNo;
    private String issueOrg;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate issueDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expireDate;

    private Integer longTermFlag;
    private String fileUrl;
    private Integer reminderDays;
    private Integer version;

    public OaSupplierQualification toEntity() {
        OaSupplierQualification entity = new OaSupplierQualification();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
