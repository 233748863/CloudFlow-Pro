package com.cloudflow.oa.kb.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 发表划词批注或回复 DTO。
 */
@Data
public class KbPageCommentCreateDTO {

    private Long parentCommentId;

    @Size(max = 64, message = "块标识不能超过64个字符")
    private String blockId;

    @Size(max = 500, message = "划词引用不能超过500个字符")
    private String quoteText;

    @NotBlank(message = "批注内容不能为空")
    @Size(max = 2000, message = "批注内容不能超过2000个字符")
    private String content;

    private List<Long> mentionUserIds;
}
