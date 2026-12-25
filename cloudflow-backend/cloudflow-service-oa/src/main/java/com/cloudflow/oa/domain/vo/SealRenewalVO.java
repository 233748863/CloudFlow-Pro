package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaSealRenewal;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 印章续期申请视图对象
 */
@Data
public class SealRenewalVO {

    private Long id;
    private Long tenantId;
    private String instanceId;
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
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static SealRenewalVO from(OaSealRenewal entity) {
        if (entity == null) {
            return null;
        }
        SealRenewalVO vo = new SealRenewalVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
