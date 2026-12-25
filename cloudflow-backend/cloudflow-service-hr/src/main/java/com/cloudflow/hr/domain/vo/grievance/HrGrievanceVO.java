package com.cloudflow.hr.domain.vo.grievance;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 员工申诉 VO。
 */
@Data
@Schema(name = "HrGrievanceVO", description = "员工申诉 VO")
public class HrGrievanceVO {

    private Long grievanceId;
    private String grievanceNo;
    private Long employeeId;
    private String employeeName;
    private Long deptId;
    private String grievanceType;
    private String subject;
    private String description;
    private String cause;
    private String expectation;
    private String againstType;
    private Long againstId;
    private String againstName;
    private String relatedBizType;
    private Long relatedBizId;
    private String attachmentUrl;
    private String priority;
    private String status;
    private Long handlerId;
    private String handlerName;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime acceptTime;
    private String resolutionDetail;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate resolutionDate;
    private Integer satisfiedFlag;
    private Long escalatedDisputeId;
    private String instanceId;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
