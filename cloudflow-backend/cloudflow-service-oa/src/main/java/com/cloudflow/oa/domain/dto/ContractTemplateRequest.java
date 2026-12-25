package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaContractTemplate;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;

@Data
public class ContractTemplateRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long tenantId;
    private String templateCode;
    private String templateName;
    private String category;
    private String content;
    private String variables;
    private String status;
    private String remark;
    private Integer version;

    public OaContractTemplate toEntity() {
        OaContractTemplate entity = new OaContractTemplate();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
