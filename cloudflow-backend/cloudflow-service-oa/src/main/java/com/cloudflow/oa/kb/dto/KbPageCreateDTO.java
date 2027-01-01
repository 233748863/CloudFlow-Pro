package com.cloudflow.oa.kb.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 新建知识空间页面 DTO。
 */
@Data
public class KbPageCreateDTO {

    @NotNull(message = "所属知识空间ID不能为空")
    private Long spaceId;

    private Long parentPageId;

    @NotBlank(message = "文档标题不能为空")
    @Size(max = 255, message = "文档标题不能超过255个字符")
    private String title;

    @Size(max = 500, message = "文档摘要不能超过500个字符")
    private String summary;

    private String contentJson;

    private String contentHtml;

    private String contentPlain;

    private String permissionMode;

    private Integer crmSnippetFlag;

    private Integer externalVisibleFlag;

    private Integer sortNo;

    @Valid
    private List<KbPageLinkTargetDTO> linkTargets;
}
