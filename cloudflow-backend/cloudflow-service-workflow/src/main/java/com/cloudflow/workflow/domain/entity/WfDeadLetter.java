package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_dead_letter")
public class WfDeadLetter implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private String sourceType;
    private String streamKey;
    private String instanceId;
    private String nodeKey;
    private String businessType;
    private Long businessId;
    private String dedupKey;
    private String payloadJson;
    private Integer retryCount;
    private String lastError;
    private String status;
    @Version
    private Integer lockVersion;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
