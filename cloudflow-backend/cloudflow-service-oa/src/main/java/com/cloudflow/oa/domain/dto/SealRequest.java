package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaSeal;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 印章台账请求/查询参数
 */
@Data
public class SealRequest {

    private Long sealId;
    private String sealCode;
    private String sealName;
    private String sealType;
    private String sealNo;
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

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime borrowDueTime;

    private String remark;
    private Integer version;

    public OaSeal toEntity() {
        OaSeal entity = new OaSeal();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
