package com.cloudflow.workflow.domain.vo;

import com.cloudflow.workflow.domain.entity.WfHotUpdateRecord;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 流程热更新迁移记录视图。
 */
@Data
public class HotUpdateRecordVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private String processKey;
    private Integer fromVersion;
    private Integer toVersion;
    private String migrationMode;
    private Integer totalInstances;
    private Integer migratedCount;
    private Integer skippedCount;
    private Integer failedCount;
    private String executedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime executedAt;
    private String detailsJson;

    public static HotUpdateRecordVO from(WfHotUpdateRecord entity) {
        if (entity == null) {
            return null;
        }
        HotUpdateRecordVO vo = new HotUpdateRecordVO();
        vo.setId(entity.getId());
        vo.setProcessKey(entity.getProcessKey());
        vo.setFromVersion(entity.getFromVersion());
        vo.setToVersion(entity.getToVersion());
        vo.setMigrationMode(entity.getMigrationMode());
        vo.setTotalInstances(entity.getTotalInstances());
        vo.setMigratedCount(entity.getMigratedCount());
        vo.setSkippedCount(entity.getSkippedCount());
        vo.setFailedCount(entity.getFailedCount());
        vo.setExecutedBy(entity.getExecutedBy());
        vo.setExecutedAt(entity.getExecutedAt());
        vo.setDetailsJson(entity.getDetailsJson());
        return vo;
    }
}
