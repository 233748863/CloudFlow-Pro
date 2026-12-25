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
@TableName(value = "hr_offer", autoResultMap = true)
public class HrOffer implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String offerNo;

    private Long candidateId;

    private Long positionId;

    @JsonIgnore
    @EncryptField
    @TableField("salary")
    private String salaryText;

    private LocalDate expectedArrivalDate;

    private LocalDate expireDate;

    private String offerContent;

    private String status;

    private String processInstanceId;

    private String createBy;

    private String updateBy;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    public BigDecimal getSalary() {
        return HrFieldCodec.parseDecimal(salaryText);
    }

    public void setSalary(BigDecimal salary) {
        this.salaryText = HrFieldCodec.formatDecimal(salary);
    }
}
