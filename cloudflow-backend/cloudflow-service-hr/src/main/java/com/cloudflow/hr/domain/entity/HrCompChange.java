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
@TableName("hr_comp_change")
public class HrCompChange implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String changeNo;

    private Long employeeId;

    private String changeType;

    private Long salaryComponentId;

    private Long payrollPeriodId;

    private String sourceBizType;

    private String sourceBizId;

    @JsonIgnore
    @EncryptField
    @TableField("before_total")
    private String beforeTotalText;

    @JsonIgnore
    @EncryptField
    @TableField("after_total")
    private String afterTotalText;

    @JsonIgnore
    @EncryptField
    @TableField("change_amount")
    private String changeAmountText;

    private LocalDate effectiveDate;

    private String reason;

    private String status;

    private String processInstanceId;

    private String createBy;

    private String updateBy;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    public BigDecimal getBeforeTotal() {
        return HrFieldCodec.parseDecimal(beforeTotalText);
    }

    public void setBeforeTotal(BigDecimal beforeTotal) {
        this.beforeTotalText = HrFieldCodec.formatDecimal(beforeTotal);
    }

    public BigDecimal getAfterTotal() {
        return HrFieldCodec.parseDecimal(afterTotalText);
    }

    public void setAfterTotal(BigDecimal afterTotal) {
        this.afterTotalText = HrFieldCodec.formatDecimal(afterTotal);
    }

    public BigDecimal getChangeAmount() {
        return HrFieldCodec.parseDecimal(changeAmountText);
    }

    public void setChangeAmount(BigDecimal changeAmount) {
        this.changeAmountText = HrFieldCodec.formatDecimal(changeAmount);
    }
}
