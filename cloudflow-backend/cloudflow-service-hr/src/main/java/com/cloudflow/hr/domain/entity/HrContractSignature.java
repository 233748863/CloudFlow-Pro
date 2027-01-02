package com.cloudflow.hr.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("hr_contract_signature")
public class HrContractSignature implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long contractId;

    private String signerType;

    private Long signerId;

    private String signMethod;

    private String signStatus;

    private LocalDateTime signTime;

    private String ipAddress;

    private Long signatureFileId;

    private String esignTransactionId;

    private String esignDocHash;

    private Integer otpVerifiedFlag;

    private String processInstanceId;

    private LocalDateTime expireTime;

    private String remark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private String createBy;

    private String updateBy;

    private Integer deleted;
}
