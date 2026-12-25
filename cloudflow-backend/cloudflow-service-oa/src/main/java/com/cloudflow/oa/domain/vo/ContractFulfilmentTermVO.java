package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaContractFulfilmentTerm;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class ContractFulfilmentTermVO implements Serializable {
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
    private Integer fulfilledFlag;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate fulfilledDate;
    private Long fulfilledBy;
    private String fulfilledByName;
    private String evidenceFileUrl;
    private String evidenceRemark;
    private Integer overdueFlag;
    private Integer waivedFlag;
    private String waivedReason;
    private Integer sortNo;
    private String remark;
    private Integer deleted;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static ContractFulfilmentTermVO from(OaContractFulfilmentTerm entity) {
        if (entity == null) {
            return null;
        }
        ContractFulfilmentTermVO vo = new ContractFulfilmentTermVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
