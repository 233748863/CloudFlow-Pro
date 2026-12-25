package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaKnowledgeTemplate;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 知识库模板视图对象
 */
@Data
public class KnowledgeTemplateVO {

    private Long id;
    private Long tenantId;
    private String templateCode;
    private String templateName;
    private String category;
    private String summary;
    private String content;
    private String coverUrl;
    private String status;
    private Integer usageCount;
    private Integer version;
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static KnowledgeTemplateVO from(OaKnowledgeTemplate entity) {
        if (entity == null) {
            return null;
        }
        KnowledgeTemplateVO vo = new KnowledgeTemplateVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
