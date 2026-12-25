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
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("hr_employee_benefit")
public class HrEmployeeBenefit implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long employeeId;

    private Long schemeId;

    @JsonIgnore
    @EncryptField
    @TableField("base_amount")
    private String baseAmountText;

    private LocalDate effectiveDate;

    private String status;

    private String createBy;

    private String updateBy;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    public BigDecimal getBaseAmount() {
        return HrFieldCodec.parseDecimal(baseAmountText);
    }

    public void setBaseAmount(BigDecimal baseAmount) {
        this.baseAmountText = HrFieldCodec.formatDecimal(baseAmount);
    }
}
