package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaActivityType;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class ActivityTypeVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long typeId;
    private Long tenantId;
    private String typeCode;
    private String typeName;
    private Integer billableDefaultFlag;
    private Integer sortNo;
    private String status;
    private String remark;
    private Integer deleted;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static ActivityTypeVO from(OaActivityType entity) {
        if (entity == null) {
            return null;
        }
        ActivityTypeVO vo = new ActivityTypeVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
