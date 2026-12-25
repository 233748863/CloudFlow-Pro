package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaSupplierQualification;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 供应商资质视图对象
 */
@Data
public class SupplierQualificationVO {

    private Long qualificationId;
    private Long tenantId;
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
    private String verifyStatus;
    private Long verifyBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime verifyTime;

    private String rejectReason;
    private Integer reminderDays;
    private Integer version;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static SupplierQualificationVO from(OaSupplierQualification entity) {
        if (entity == null) {
            return null;
        }
        SupplierQualificationVO vo = new SupplierQualificationVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
