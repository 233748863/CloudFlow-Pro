package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaContractTemplateTerm;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;

@Data
public class ContractTemplateTermRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long templateTermId;
    private Long tenantId;
    private Long templateId;
    private Integer termNo;
    private String termCategory;
    private String termContent;
    private String requirement;
    private String responsibleParty;
    private Integer deadlineOffsetDays;
    private Integer sortNo;

    public OaContractTemplateTerm toEntity() {
        OaContractTemplateTerm entity = new OaContractTemplateTerm();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
