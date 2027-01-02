package com.cloudflow.oa.domain.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 发票验真请求参数
 */
@Data
public class InvoiceVerifyRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 校验码（后6位或全码；数电票20位号码可不传） */
    private String verifyCode;
}
