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
@TableName("hr_recruitment_requisition")
public class HrRecruitmentRequisition implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String requisitionNo;

    private String title;

    private Long deptId;

    private Long positionId;

    private Integer headcount;

    private Integer hiredCount;

    @JsonIgnore
    @EncryptField
    @TableField("salary_min")
    private String salaryMinText;

    @JsonIgnore
    @EncryptField
    @TableField("salary_max")
    private String salaryMaxText;

    private LocalDate expectedArrivalDate;

    private String reason;

    private String requirements;

    private String status;

    private String processInstanceId;

    private String createBy;

    private String updateBy;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    public BigDecimal getSalaryMin() {
        return HrFieldCodec.parseDecimal(salaryMinText);
    }

    public void setSalaryMin(BigDecimal salaryMin) {
        this.salaryMinText = HrFieldCodec.formatDecimal(salaryMin);
    }

    public BigDecimal getSalaryMax() {
        return HrFieldCodec.parseDecimal(salaryMaxText);
    }

    public void setSalaryMax(BigDecimal salaryMax) {
        this.salaryMaxText = HrFieldCodec.formatDecimal(salaryMax);
    }
}
