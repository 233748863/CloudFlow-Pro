package com.cloudflow.hr.domain.vo.grievance;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 申诉附件上传结果 VO。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "HrGrievanceUploadVO", description = "申诉附件上传结果 VO")
public class HrGrievanceUploadVO {

    private Long fileId;
    private String fileName;
}
