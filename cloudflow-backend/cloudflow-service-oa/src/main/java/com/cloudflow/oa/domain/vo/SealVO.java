package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaSeal;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 印章台账视图对象
 */
@Data
public class SealVO {

    private Long sealId;
    private Long tenantId;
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
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static SealVO from(OaSeal entity) {
        if (entity == null) {
            return null;
        }
        SealVO vo = new SealVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
