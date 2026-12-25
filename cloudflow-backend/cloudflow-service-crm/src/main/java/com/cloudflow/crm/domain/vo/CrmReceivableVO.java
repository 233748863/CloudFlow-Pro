package com.cloudflow.crm.domain.vo;

import com.cloudflow.crm.domain.CrmReceivable;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class CrmReceivableVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long receivableId;
    private Long tenantId;
    private Long customerId;
    private String customerName;
    private Long contractId;
    private String contractNo;
    private String receivableNo;
    private String receivableName;
    private BigDecimal plannedAmount;
    private BigDecimal receivedAmount;
    private BigDecimal outstandingAmount;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dueDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate receivedDate;
    private String invoiceStatus;
    private Long invoiceId;
    private Long ownerId;
    private String ownerName;
    private String remark;
    private String status;
    private Integer version;
    private Boolean bindingLocked;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static CrmReceivableVO from(CrmReceivable entity) {
        if (entity == null) {
            return null;
        }
        CrmReceivableVO vo = new CrmReceivableVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
