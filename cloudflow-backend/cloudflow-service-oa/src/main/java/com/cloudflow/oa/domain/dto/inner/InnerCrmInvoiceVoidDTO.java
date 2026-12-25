package com.cloudflow.oa.domain.dto.inner;

import lombok.Data;
import org.springframework.util.StringUtils;

import java.io.Serializable;

/**
 * CRM 内部调用 OA 作废发票的请求 DTO。
 */
@Data
public class InnerCrmInvoiceVoidDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String remark;
    private String reason;

    public String resolveRemark() {
        if (StringUtils.hasText(this.remark)) {
            return this.remark;
        }
        return this.reason;
    }
}
