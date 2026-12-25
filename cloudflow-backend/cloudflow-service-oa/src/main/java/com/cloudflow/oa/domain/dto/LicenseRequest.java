package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaLicense;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;

/**
 * 证照台账请求/查询参数
 */
@Data
public class LicenseRequest {

    private Long licenseId;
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

    public OaLicense toEntity() {
        OaLicense entity = new OaLicense();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
