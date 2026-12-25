package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaBudgetAdjustment;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class BudgetAdjustmentVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long adjustmentId;
    private Long tenantId;
    private String instanceId;
    private String adjustmentNo;
    private Long budgetId;
    private String budgetNo;
    private String adjustmentType;
    private String subjectCode;
    private String subjectName;
    private BigDecimal changeAmount;
    private String reason;
    private String status;
    private Integer deleted;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static BudgetAdjustmentVO from(OaBudgetAdjustment entity) {
        if (entity == null) {
            return null;
        }
        BudgetAdjustmentVO vo = new BudgetAdjustmentVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
