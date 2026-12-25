package com.cloudflow.crm.domain.vo;

import com.cloudflow.crm.domain.CrmSlaPriority;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;

@Data
public class CrmSlaPriorityVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long priorityId;
    private Long tenantId;
    private Long policyId;
    private String priorityCode;
    private String priorityName;
    private Integer firstResponseMinutes;
    private Integer resolutionMinutes;
    private Integer sortNo;

    public static CrmSlaPriorityVO from(CrmSlaPriority entity) {
        if (entity == null) {
            return null;
        }
        CrmSlaPriorityVO vo = new CrmSlaPriorityVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
