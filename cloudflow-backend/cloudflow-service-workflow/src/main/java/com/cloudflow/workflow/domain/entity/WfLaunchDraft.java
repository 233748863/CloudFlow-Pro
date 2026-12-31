package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_launch_draft")
public class WfLaunchDraft implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.INPUT)
    private String draftId;
    private Long tenantId;
    private String definitionId;
    private String definitionVersionId;
    private Long userId;
    private String title;
    private String formDataJson;
    private String nodeAssigneesJson;
    private String snapshotDigest;
    @Version
    private Integer lockVersion;
    private LocalDateTime lastSavedAt;
    private LocalDateTime expireAt;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
