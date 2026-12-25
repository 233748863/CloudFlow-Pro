package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaLicenseBorrow;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 证照借用申请请求/查询参数
 */
@Data
public class LicenseBorrowRequest {

    private Long id;
    private String borrowNo;
    private Long licenseId;
    private String licenseName;
    private Long userId;
    private String userName;
    private Long deptId;
    private String deptName;
    private String purpose;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expectedBorrowTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expectedReturnTime;

    private String attachmentUrl;
    private String status;
    private Integer version;

    public OaLicenseBorrow toEntity() {
        OaLicenseBorrow entity = new OaLicenseBorrow();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
