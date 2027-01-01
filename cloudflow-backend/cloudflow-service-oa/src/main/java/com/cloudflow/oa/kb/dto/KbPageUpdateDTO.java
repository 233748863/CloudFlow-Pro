package com.cloudflow.oa.kb.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 保存/更新知识空间页面 DTO（含乐观锁 version）。
 */
@Data
public class KbPageUpdateDTO {

    @NotBlank(message = "文档标题不能为空")
    @Size(max = 255, message = "文档标题不能超过255个字符")
    private String title;

    @Size(max = 500, message = "文档摘要不能超过500个字符")
    private String summary;

    private String contentJson;

    private String contentHtml;

    private String contentPlain;

    private Integer crmSnippetFlag;

    private Integer externalVisibleFlag;

    private Integer mandatoryReadFlag;

    private String mandatoryScopeType;

    private List<Long> mandatoryScopeIds;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime readDeadline;

    private Integer version;

    private Boolean publish;

    @Valid
    private List<KbPageLinkTargetDTO> linkTargets;
}
