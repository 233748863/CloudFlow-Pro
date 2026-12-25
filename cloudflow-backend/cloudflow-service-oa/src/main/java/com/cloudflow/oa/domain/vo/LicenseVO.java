package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaLicense;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 证照台账视图对象
 */
@Data
public class LicenseVO {

    private Long licenseId;
    private Long tenantId;
    private String licenseCode;
    private String licenseName;
    private String licenseType;
    private String licenseNo;
    private String issuer;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate issueDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expireDate;

    private Long keeperId;
    private String keeperName;
    private String location;
    private String attachmentUrl;
    private String status;
    private String remark;
    private Integer version;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static LicenseVO from(OaLicense entity) {
        if (entity == null) {
            return null;
        }
        LicenseVO vo = new LicenseVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
