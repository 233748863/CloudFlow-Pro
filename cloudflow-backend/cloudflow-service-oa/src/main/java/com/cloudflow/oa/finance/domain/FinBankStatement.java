package com.cloudflow.oa.finance.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("fin_bank_statement")
public class FinBankStatement implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long statementId;
    private Long tenantId;
    private String bankAccountNo;
    private String bankName;
    private LocalDate txDate;
    private String serialNo;
    private String direction;
    private BigDecimal amount;
    private String counterpartyName;
    private String counterpartyAccount;
    private String purpose;
    private String matchStatus;
    private String matchedBizType;
    private Long matchedBizId;
    private String matchedBizNo;
    private Long matchedVoucherId;
    private String matchedBy;
    private LocalDateTime matchedTime;
    private Integer deleted;
    @Version
    private Integer version;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
