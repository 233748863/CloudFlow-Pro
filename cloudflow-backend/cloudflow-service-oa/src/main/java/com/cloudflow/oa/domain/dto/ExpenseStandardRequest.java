package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaExpenseStandard;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 费用标准请求对象
 */
@Data
public class ExpenseStandardRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long standardId;
    private String positionLevel;
    private String category;
    private String city;
    private BigDecimal limitAmount;
    private String limitType;
    private String status;
    private String remark;
    private Integer version;

    public OaExpenseStandard toEntity() {
        OaExpenseStandard entity = new OaExpenseStandard();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
