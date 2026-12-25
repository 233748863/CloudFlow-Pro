package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaLicenseRenewal;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 证照续期申请视图对象
 */
@Data
public class LicenseRenewalVO {

    private Long id;
    private Long tenantId;
    private String instanceId;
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
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static LicenseRenewalVO from(OaLicenseRenewal entity) {
        if (entity == null) {
            return null;
        }
        LicenseRenewalVO vo = new LicenseRenewalVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
