package com.cloudflow.auth.webhook.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 按故障时间窗批量重放 Webhook 消息入参（最长回溯 7 天，单次最多 5000 条）。
 */
@Data
public class WebhookReplayWindowDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    @NotNull(message = "开始时间不能为空")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @NotNull(message = "结束时间不能为空")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    private List<String> statuses;

    @Min(value = 1, message = "批量上限至少为1条")
    @Max(value = 5000, message = "单次批量重放上限为5000条")
    private Integer limit;
}
