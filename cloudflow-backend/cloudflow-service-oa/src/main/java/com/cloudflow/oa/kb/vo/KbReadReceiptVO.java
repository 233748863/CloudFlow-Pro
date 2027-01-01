package com.cloudflow.oa.kb.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 强制必读制度单人签收记录 VO。
 */
@Data
public class KbReadReceiptVO {

    private Long id;

    private Long pageId;

    private Integer pageVersionNo;

    private Long userId;

    private String userName;

    private Long deptId;

    private String deptName;

    private Integer requiredFlag;

    private String ackStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime ackTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastRemindTime;
}
