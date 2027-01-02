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
@TableName("fin_voucher")
public class FinVoucher implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long voucherId;
    private Long tenantId;
    private String voucherNo;
    private String periodMonth;
    private LocalDate voucherDate;
    private String voucherWord;
    private String summary;
    private String sourceType;
    private Long sourceId;
    private String sourceNo;
    private BigDecimal totalDebit;
    private BigDecimal totalCredit;
    private String status;
    private String postedBy;
    private LocalDateTime postedTime;
    private Long reversedVoucherId;
    private Integer deleted;
    @Version
    private Integer version;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
