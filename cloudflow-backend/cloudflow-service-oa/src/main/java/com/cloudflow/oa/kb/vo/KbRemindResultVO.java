package com.cloudflow.oa.kb.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 必读制度未读人员催办结果 VO。
 */
@Data
public class KbRemindResultVO {

    private Long pageId;

    private Integer remindedCount;

    private List<Long> remindedUserIds = new ArrayList<>();

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime remindTime;
}
