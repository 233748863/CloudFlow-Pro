package com.cloudflow.hr.domain.vo.grievance;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 员工申诉处理记录 VO。
 */
@Data
@Schema(name = "HrGrievanceRecordVO", description = "员工申诉处理记录 VO")
public class HrGrievanceRecordVO {

    private Long recordId;
    private Long grievanceId;
    private String recordType;
    private Long operatorId;
    private String operatorName;
    private String operatorRole;
    private String content;
    private String attachmentUrl;
    private Integer visibleToEmployeeFlag;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
