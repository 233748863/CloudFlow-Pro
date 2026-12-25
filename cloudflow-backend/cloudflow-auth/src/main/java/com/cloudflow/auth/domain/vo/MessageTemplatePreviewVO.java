package com.cloudflow.auth.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 消息模板渲染预览结果视图。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MessageTemplatePreviewVO {
    private String title;
    private String content;
}
