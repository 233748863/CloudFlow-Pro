package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_copy_record")
public class WfCopyRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long copyId;
    private Long tenantId;
    private String instanceId;
    private String processKey;
    private String title;
    private String nodeKey;
    private String nodeName;
    private Long startUserId;
    private String startUserName;
    private Long userId;
    private Integer isRead;
    private LocalDateTime readTime;
    private LocalDateTime createTime;
}
