package com.cloudflow.hr.domain.vo;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * HR 模块统一错误响应对象。
 */
public record HrErrorResponseVO(
        String code,
        String message,
        Map<String, ?> data,
        LocalDateTime timestamp,
        String path
) {
}
