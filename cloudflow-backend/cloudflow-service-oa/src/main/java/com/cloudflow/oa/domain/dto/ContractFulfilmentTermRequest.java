package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaContractFulfilmentTerm;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.time.LocalDate;

@Data
public class ContractFulfilmentTermRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long termId;
    private Long tenantId;
    private Long contractId;
    private Integer termNo;
    private String termCategory;
    private String termContent;
    private String requirement;
    private String responsibleParty;
    private Long responsibleId;
    private String responsibleName;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate deadlineDate;
    private Integer sortNo;
    private String remark;
    private Integer version;

    public OaContractFulfilmentTerm toEntity() {
        OaContractFulfilmentTerm entity = new OaContractFulfilmentTerm();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
