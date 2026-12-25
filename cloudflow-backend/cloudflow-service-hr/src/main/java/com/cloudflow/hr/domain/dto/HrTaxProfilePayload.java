package com.cloudflow.hr.domain.dto;

import com.cloudflow.common.encrypt.annotation.EncryptField;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

@Data
public class HrTaxProfilePayload {

    private Long id;

    private Long tenantId;
    private Long employeeId;
    private String taxResidenceCity;
    private Long taxSlabId;

    @JsonIgnore
    @EncryptField
    private String thresholdText;

    private BigDecimal threshold;

    private Map<String, Object> taxConfig;

    @JsonIgnore
    @EncryptField(jsonStorage = true)
    private String taxConfigText;

    private String status;
    private LocalDateTime createTime;
    private Integer version;
    private LocalDateTime updateTime;

    public BigDecimal getThreshold() {
        if (threshold == null && thresholdText != null) {
            threshold = HrFieldCodec.parseDecimal(thresholdText);
        }
        return threshold;
    }

    public void setThreshold(BigDecimal threshold) {
        this.threshold = threshold;
        this.thresholdText = HrFieldCodec.formatDecimal(threshold);
    }

    public Map<String, Object> getTaxConfig() {
        if (taxConfig == null && taxConfigText != null) {
            taxConfig = HrFieldCodec.parseJsonMap(taxConfigText);
        }
        return taxConfig;
    }

    public void setTaxConfig(Map<String, Object> taxConfig) {
        this.taxConfig = taxConfig;
        this.taxConfigText = HrFieldCodec.formatJson(taxConfig);
    }
}
