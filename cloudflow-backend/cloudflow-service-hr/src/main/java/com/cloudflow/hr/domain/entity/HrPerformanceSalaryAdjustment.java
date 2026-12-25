package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.cloudflow.common.encrypt.annotation.EncryptField;
import com.cloudflow.hr.domain.dto.HrFieldCodec;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("hr_performance_salary_adjustment")
public class HrPerformanceSalaryAdjustment implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long objectiveId;

    private Long employeeId;

    private Long compChangeId;

    @JsonIgnore
    @EncryptField
    @TableField("adjustment_amount")
    private String adjustmentAmountText;

    private String reason;

    private String status;

    private LocalDateTime createTime;

    @Version
    private Integer version;

    private LocalDateTime updateTime;

    public BigDecimal getAdjustmentAmount() {
        return HrFieldCodec.parseDecimal(adjustmentAmountText);
    }

    public void setAdjustmentAmount(BigDecimal adjustmentAmount) {
        this.adjustmentAmountText = HrFieldCodec.formatDecimal(adjustmentAmount);
    }
}
