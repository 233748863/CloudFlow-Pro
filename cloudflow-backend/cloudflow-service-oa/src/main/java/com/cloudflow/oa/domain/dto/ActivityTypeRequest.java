package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaActivityType;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;

@Data
public class ActivityTypeRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long typeId;
    private Long tenantId;
    private String typeCode;
    private String typeName;
    private Integer billableDefaultFlag;
    private Integer sortNo;
    private String status;
    private String remark;
    private Integer version;

    public OaActivityType toEntity() {
        OaActivityType entity = new OaActivityType();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
