package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaSealHandoverLog;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 用印借还交接日志视图对象
 */
@Data
public class SealHandoverLogVO {

    private Long id;
    private Long tenantId;
    private Long applicationId;
    private Long sealId;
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

    public static SealHandoverLogVO from(OaSealHandoverLog entity) {
        if (entity == null) {
            return null;
        }
        SealHandoverLogVO vo = new SealHandoverLogVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
