package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.VehicleExpense;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 车辆费用视图对象
 */
@Data
public class VehicleExpenseVO {

    private Long expenseId;
    private Long vehicleId;
    private Long usageId;
    private String expenseType;
    private BigDecimal amount;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expenseDate;

    private String description;
    private String receiptUrl;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private Long tenantId;
    private String vehiclePlate;

    public static VehicleExpenseVO from(VehicleExpense entity) {
        if (entity == null) {
            return null;
        }
        VehicleExpenseVO vo = new VehicleExpenseVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
