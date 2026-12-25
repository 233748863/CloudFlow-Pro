package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaContractTemplate;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class ContractTemplateVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long tenantId;
    private String templateCode;
    private String templateName;
    private String category;
    private String content;
    private String variables;
    private String status;
    private Long usageCount;
    private String remark;
    private Integer deleted;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static ContractTemplateVO from(OaContractTemplate entity) {
        if (entity == null) {
            return null;
        }
        ContractTemplateVO vo = new ContractTemplateVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
