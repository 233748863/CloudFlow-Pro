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
import java.util.Map;
import lombok.Data;

@Data
@TableName("hr_tax_profile")
public class HrTaxProfile implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long employeeId;

    private String taxResidenceCity;

    private Long taxSlabId;

    @JsonIgnore
    @EncryptField
    @TableField("threshold")
    private String thresholdText;

    @JsonIgnore
    @EncryptField(jsonStorage = true)
    @TableField("tax_config")
    private String taxConfigText;

    private String status;

    private LocalDateTime createTime;

    @Version
    private Integer version;

    private LocalDateTime updateTime;

    public BigDecimal getThreshold() {
        return HrFieldCodec.parseDecimal(thresholdText);
    }

    public void setThreshold(BigDecimal threshold) {
        this.thresholdText = HrFieldCodec.formatDecimal(threshold);
    }

    public Map<String, Object> getTaxConfig() {
        return HrFieldCodec.parseJsonMap(taxConfigText);
    }

    public void setTaxConfig(Map<String, Object> taxConfig) {
        this.taxConfigText = HrFieldCodec.formatJson(taxConfig);
    }
}
