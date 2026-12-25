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
import java.util.Map;
import lombok.Data;

@Data
@TableName("hr_employee_comp")
public class HrEmployeeComp implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long employeeId;

    private Long structureId;

    private Long gradeId;

    @JsonIgnore
    @EncryptField(jsonStorage = true)
    @TableField("component_values")
    private String componentValuesText;

    @JsonIgnore
    @EncryptField
    @TableField("total_salary")
    private String totalSalaryText;

    private LocalDate effectiveDate;

    private String status;

    private String createBy;

    private String updateBy;

    private Integer deleted;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    public Map<String, Object> getComponentValues() {
        return HrFieldCodec.parseJsonMap(componentValuesText);
    }

    public void setComponentValues(Map<String, Object> componentValues) {
        this.componentValuesText = HrFieldCodec.formatJson(componentValues);
    }

    public BigDecimal getTotalSalary() {
        return HrFieldCodec.parseDecimal(totalSalaryText);
    }

    public void setTotalSalary(BigDecimal totalSalary) {
        this.totalSalaryText = HrFieldCodec.formatDecimal(totalSalary);
    }
}
