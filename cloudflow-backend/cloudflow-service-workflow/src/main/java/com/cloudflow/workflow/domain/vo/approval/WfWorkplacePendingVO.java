package com.cloudflow.workflow.domain.vo.approval;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

/**
 * 供 OA 工作台内部聚合调用的待办摘要 VO
 */
@Data
public class WfWorkplacePendingVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private int pendingCount;
    private int overdueCount;
    private List<PendingTaskBrief> items;

    @Data
    public static class PendingTaskBrief implements Serializable {
        private static final long serialVersionUID = 1L;

        private String taskId;
        private String instanceId;
        private String processNo;
        private String title;
        private String processName;
        private String nodeName;
        private String startUserName;
        private String priority;
        private Integer isTimeout;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime dueTime;
    }
}
