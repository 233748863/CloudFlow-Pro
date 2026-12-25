package com.cloudflow.workflow.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 流程抄送记录纯物理表实体（严格 1:1 映射 wf_process_copy 表，零非表字段）。
 */
@Data
@TableName("wf_process_copy")
public class WfProcessCopy implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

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
}
