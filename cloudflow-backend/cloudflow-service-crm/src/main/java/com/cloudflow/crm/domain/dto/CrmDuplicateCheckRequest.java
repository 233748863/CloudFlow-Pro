package com.cloudflow.crm.domain.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 线索/客户查重请求参数
 */
@Data
public class CrmDuplicateCheckRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private String name;
    private String companyName;
    private String phone;
    private String mobile;
    private String email;
    private String creditCode;
    private Long excludeId;
}
