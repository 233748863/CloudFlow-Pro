package com.cloudflow.oa.finance.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
@TableName("fin_voucher_line")
public class FinVoucherLine implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long lineId;
    private Long tenantId;
    private Long voucherId;
    private Integer lineNo;
    private String accountCode;
    private String accountName;
    private String summary;
    private BigDecimal debitAmount;
    private BigDecimal creditAmount;
    private String auxType;
    private Long auxId;
    private String auxName;
}
