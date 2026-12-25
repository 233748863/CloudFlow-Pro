package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaExpenseStandard;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 费用标准视图对象
 */
@Data
public class ExpenseStandardVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long standardId;
    private Long tenantId;
    private String positionLevel;
    private String category;
    private String city;
    private BigDecimal limitAmount;
    private String limitType;
    private String status;
    private String remark;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static ExpenseStandardVO from(OaExpenseStandard entity) {
        if (entity == null) {
            return null;
        }
        ExpenseStandardVO vo = new ExpenseStandardVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
