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
@TableName("hr_tax_deduction")
public class HrTaxDeduction implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long employeeId;

    private String deductionType;

    @JsonIgnore
    @EncryptField
    @TableField("amount")
    private String amountText;

    private LocalDate startDate;

    private LocalDate endDate;

    private String status;

    private String declareStatus;

    private String proofFileUrl;

    private Long verifyBy;

    private LocalDateTime verifyTime;

    private String rejectReason;

    private String remark;

    private String createBy;

    private String updateBy;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    public BigDecimal getAmount() {
        return HrFieldCodec.parseDecimal(amountText);
    }

    public void setAmount(BigDecimal amount) {
        this.amountText = HrFieldCodec.formatDecimal(amount);
    }
}
