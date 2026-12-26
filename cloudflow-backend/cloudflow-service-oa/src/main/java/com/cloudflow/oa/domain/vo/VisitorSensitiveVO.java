package com.cloudflow.oa.domain.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 访客预约敏感联系方式明文视图（仅授权且审计记录后返回）
 */
@Data
public class VisitorSensitiveVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long visitorId;
    private String visitorPhone;
    private String idCard;
}
