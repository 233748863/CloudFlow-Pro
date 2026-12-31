package com.cloudflow.workflow.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("wf_hot_migration_log")
public class WfHotMigrationLog implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private String definitionId;
    private String processKey;
    private Integer fromVersionNo;
    private Integer toVersionNo;
    private String migrationMode;
    private Integer totalCount;
    private Integer migratedCount;
    private Integer skippedCount;
    private Integer failedCount;
    private String detailJson;
    private Long executedBy;
    private String executedByName;
    private LocalDateTime executedAt;
}
