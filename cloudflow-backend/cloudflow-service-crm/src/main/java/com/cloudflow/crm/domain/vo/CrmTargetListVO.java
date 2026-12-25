package com.cloudflow.crm.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CrmTargetListVO {
    private Long listId;
    private String listCode;
    private String listName;
    private String description;
    private Integer memberCount;
    private Integer optedOutCount;
    private String sourceType;
    private String queryCondition;
    private Long ownerId;
    private Long deptId;
    private String status;
    private Integer version;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
