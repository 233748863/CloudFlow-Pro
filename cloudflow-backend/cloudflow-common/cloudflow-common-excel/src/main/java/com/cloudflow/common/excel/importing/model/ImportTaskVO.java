package com.cloudflow.common.excel.importing.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 批量导入任务响应视图对象（隔离数据库实体 {@link ImportTask}）。
 */
@Data
public class ImportTaskVO {
    private Long taskId;
    private Long tenantId;
    private String taskNo;
    private String bizType;
    private String bizName;
    private String fileName;
    private String fileUrl;
    private Long fileSize;
    private Integer totalRows;
    private Integer validRows;
    private Integer invalidRows;
    private Integer successRows;
    private Integer failRows;
    private String status;
    private String errorFileUrl;
    private Long operatorId;
    private String operatorName;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
    private Long durationMs;
    private String errorMessage;
    private Long jobLogId;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static ImportTaskVO fromEntity(ImportTask entity) {
        if (entity == null) {
            return null;
        }
        ImportTaskVO vo = new ImportTaskVO();
        vo.setTaskId(entity.getTaskId());
        vo.setTenantId(entity.getTenantId());
        vo.setTaskNo(entity.getTaskNo());
        vo.setBizType(entity.getBizType());
        vo.setBizName(entity.getBizName());
        vo.setFileName(entity.getFileName());
        vo.setFileUrl(entity.getFileUrl());
        vo.setFileSize(entity.getFileSize());
        vo.setTotalRows(entity.getTotalRows());
        vo.setValidRows(entity.getValidRows());
        vo.setInvalidRows(entity.getInvalidRows());
        vo.setSuccessRows(entity.getSuccessRows());
        vo.setFailRows(entity.getFailRows());
        vo.setStatus(entity.getStatus());
        vo.setErrorFileUrl(entity.getErrorFileUrl());
        vo.setOperatorId(entity.getOperatorId());
        vo.setOperatorName(entity.getOperatorName());
        vo.setStartTime(entity.getStartTime());
        vo.setEndTime(entity.getEndTime());
        vo.setDurationMs(entity.getDurationMs());
        vo.setErrorMessage(entity.getErrorMessage());
        vo.setJobLogId(entity.getJobLogId());
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateBy(entity.getUpdateBy());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }
}
