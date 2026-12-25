package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaContractAmountThreshold;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ContractAmountThresholdVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long tenantId;
    private String businessUnit;
    private BigDecimal thresholdMin;
    private BigDecimal thresholdMax;
    private String amountTier;
    private String approverRole;
    private String status;
    private String remark;
    private Integer deleted;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static ContractAmountThresholdVO from(OaContractAmountThreshold entity) {
        if (entity == null) {
            return null;
        }
        ContractAmountThresholdVO vo = new ContractAmountThresholdVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
