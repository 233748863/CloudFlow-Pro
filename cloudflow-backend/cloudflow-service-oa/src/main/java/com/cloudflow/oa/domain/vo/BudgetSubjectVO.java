package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaBudgetSubject;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class BudgetSubjectVO implements Serializable {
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
    private Integer deleted;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static BudgetSubjectVO from(OaBudgetSubject entity) {
        if (entity == null) {
            return null;
        }
        BudgetSubjectVO vo = new BudgetSubjectVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
