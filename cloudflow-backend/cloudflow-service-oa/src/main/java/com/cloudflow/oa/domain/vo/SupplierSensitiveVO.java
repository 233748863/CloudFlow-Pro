package com.cloudflow.oa.domain.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 供应商敏感联系方式明文视图（仅授权且审计记录后返回）
 */
@Data
public class SupplierSensitiveVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long supplierId;
    private String contactPhone;
    private String contactEmail;
    private String bankAccount;
    private String address;
}
