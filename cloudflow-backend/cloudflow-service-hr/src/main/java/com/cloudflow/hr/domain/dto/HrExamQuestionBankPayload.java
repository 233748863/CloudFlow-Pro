package com.cloudflow.hr.domain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
public class HrExamQuestionBankPayload {

    private Long id;

    private Long tenantId;
    private Long categoryId;
    private String questionType;
    private String content;

    private List<Map<String, Object>> options;

    private List<Object> answer;

    private BigDecimal score;
    private Integer difficulty;
    private String analysis;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;
}
