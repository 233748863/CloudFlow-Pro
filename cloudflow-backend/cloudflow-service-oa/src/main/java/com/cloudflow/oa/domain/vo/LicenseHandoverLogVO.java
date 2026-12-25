package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaLicenseHandoverLog;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 证照借还交接日志视图对象
 */
@Data
public class LicenseHandoverLogVO {

    private Long id;
    private Long tenantId;
    private Long borrowId;
    private Long licenseId;
    private String actionType;
    private Long operatorId;
    private String operatorName;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actionTime;

    private String remark;
    private String attachmentUrl;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    public static LicenseHandoverLogVO from(OaLicenseHandoverLog entity) {
        if (entity == null) {
            return null;
        }
        LicenseHandoverLogVO vo = new LicenseHandoverLogVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
