package com.cloudflow.oa.domain.dto;

import lombok.Data;
import org.springframework.util.StringUtils;

import java.io.Serializable;

/**
 * 发票作废请求对象（兼容 remark 与 reason 字段）
 */
@Data
public class InvoiceVoidRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private String remark;
    private String reason;

    public String resolveRemark() {
        if (StringUtils.hasText(remark)) {
            return remark;
        }
        return reason;
    }
}
