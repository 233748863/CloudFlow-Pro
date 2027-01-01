package com.cloudflow.oa.kb.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 文档内双向链接目标条目 DTO。
 */
@Data
public class KbPageLinkTargetDTO {

    @NotNull(message = "目标页面ID不能为空")
    private Long targetPageId;

    @Size(max = 255, message = "引用标题不能超过255个字符")
    private String linkLabel;
}
