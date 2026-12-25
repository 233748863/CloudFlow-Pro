package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.VehicleExpense;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 车辆费用请求/查询参数
 */
@Data
public class VehicleExpenseRequest {

    private Long expenseId;
    private Long vehicleId;
    private Long usageId;
    private String expenseType;
    private BigDecimal amount;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expenseDate;

    private String description;
    private String receiptUrl;

    public VehicleExpense toEntity() {
        VehicleExpense entity = new VehicleExpense();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
