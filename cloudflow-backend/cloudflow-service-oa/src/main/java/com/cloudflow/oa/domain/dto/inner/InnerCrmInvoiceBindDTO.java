package com.cloudflow.oa.domain.dto.inner;

import com.cloudflow.oa.domain.OaInvoice;
import lombok.Data;

import java.io.Serializable;

/**
 * CRM 内部调用 OA 绑定发票与回款/客户/合同的请求 DTO。
 */
@Data
public class InnerCrmInvoiceBindDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long receivableId;
    private Long customerId;
    private String customerName;
    private Long contractId;
    private String contractNo;

    public OaInvoice toEntity() {
        OaInvoice entity = new OaInvoice();
        entity.setReceivableId(this.receivableId);
        entity.setCustomerId(this.customerId);
        entity.setCustomerName(this.customerName);
        entity.setContractId(this.contractId);
        entity.setContractNo(this.contractNo);
        return entity;
    }
}
