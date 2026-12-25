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
@TableName("hr_comp_grade")
public class HrCompGrade implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private String gradeCode;

    private String gradeName;

    private Long levelId;

    @JsonIgnore
    @EncryptField
    @TableField("min_salary")
    private String minSalaryText;

    @JsonIgnore
    @EncryptField
    @TableField("mid_salary")
    private String midSalaryText;

    @JsonIgnore
    @EncryptField
    @TableField("max_salary")
    private String maxSalaryText;

    private String currency;

    private Integer status;

    private LocalDateTime createTime;

    @Version
    private Integer version;

    private LocalDateTime updateTime;

    public BigDecimal getMinSalary() {
        return HrFieldCodec.parseDecimal(minSalaryText);
    }

    public void setMinSalary(BigDecimal minSalary) {
        this.minSalaryText = HrFieldCodec.formatDecimal(minSalary);
    }

    public BigDecimal getMidSalary() {
        return HrFieldCodec.parseDecimal(midSalaryText);
    }

    public void setMidSalary(BigDecimal midSalary) {
        this.midSalaryText = HrFieldCodec.formatDecimal(midSalary);
    }

    public BigDecimal getMaxSalary() {
        return HrFieldCodec.parseDecimal(maxSalaryText);
    }

    public void setMaxSalary(BigDecimal maxSalary) {
        this.maxSalaryText = HrFieldCodec.formatDecimal(maxSalary);
    }
}
