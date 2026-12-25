package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaBudgetSubject;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;

@Data
public class BudgetSubjectRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long subjectId;
    private Long tenantId;
    private String subjectCode;
    private String subjectName;
    private Long parentId;
    private String subjectType;
    private Integer sortOrder;
    private Integer enabled;
    private String remark;

    public OaBudgetSubject toEntity() {
        OaBudgetSubject entity = new OaBudgetSubject();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
