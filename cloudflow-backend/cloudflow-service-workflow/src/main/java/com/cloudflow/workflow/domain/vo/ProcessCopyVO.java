package com.cloudflow.workflow.domain.vo;

import com.cloudflow.workflow.domain.WfProcessCopy;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 流程抄送记录视图。
 */
@Data
public class ProcessCopyVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private String instanceId;
    private String processDefKey;
    private String title;
    private String nodeId;
    private String nodeName;
    private Long startUserId;
    private String startUserName;
    private Long userId;
    private String formData;
    private Integer isRead;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime readTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    public static ProcessCopyVO from(WfProcessCopy entity) {
        if (entity == null) {
            return null;
        }
        ProcessCopyVO vo = new ProcessCopyVO();
        vo.setId(entity.getId());
        vo.setInstanceId(entity.getInstanceId());
        vo.setProcessDefKey(entity.getProcessDefKey());
        vo.setTitle(entity.getTitle());
        vo.setNodeId(entity.getNodeId());
        vo.setNodeName(entity.getNodeName());
        vo.setStartUserId(entity.getStartUserId());
        vo.setStartUserName(entity.getStartUserName());
        vo.setUserId(entity.getUserId());
        vo.setFormData(entity.getFormData());
        vo.setIsRead(entity.getIsRead());
        vo.setReadTime(entity.getReadTime());
        vo.setCreateTime(entity.getCreateTime());
        return vo;
    }
}
