package com.cloudflow.oa.finance.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("fin_account")
public class FinAccount implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long accountId;
    private Long tenantId;
    private String accountCode;
    private String accountName;
    private String accountType;
    private String balanceDirection;
    private String parentCode;
    private Integer levelNo;
    private String auxiliaryType;
    private Integer isLeaf;
    private String status;
    private Integer deleted;
    @Version
    private Integer version;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
