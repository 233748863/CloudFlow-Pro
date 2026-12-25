package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaContractTemplateTerm;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class ContractTemplateTermVO implements Serializable {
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
    private Integer deleted;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static ContractTemplateTermVO from(OaContractTemplateTerm entity) {
        if (entity == null) {
            return null;
        }
        ContractTemplateTermVO vo = new ContractTemplateTermVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
