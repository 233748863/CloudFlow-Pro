package com.cloudflow.auth.webhook.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 出站 Webhook 端点创建/更新入参。
 */
@Data
public class WebhookEndpointSaveDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "端点名称不能为空")
    @Size(max = 128, message = "端点名称不能超过128个字符")
    private String endpointName;

    @Size(max = 500, message = "端点说明不能超过500个字符")
    private String description;

    @NotBlank(message = "目标 URL 不能为空")
    @Size(max = 512, message = "目标 URL 不能超过512个字符")
    private String targetUrl;

    @NotEmpty(message = "请至少订阅一个领域事件")
    private List<String> subscribedEvents;

    @Valid
    private List<WebhookHeaderItemDTO> customHeaders;

    @Min(value = 1000, message = "请求超时不能小于1000毫秒")
    @Max(value = 15000, message = "请求超时上限为15000毫秒")
    private Integer timeoutMs;

    @Min(value = 1, message = "单端点并发上限不能小于1")
    @Max(value = 20, message = "单端点并发上限不能超过20")
    private Integer maxConcurrency;

    private Integer version;
}
