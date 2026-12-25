package com.cloudflow.auth.domain.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDate;

/**
 * 法律协议发布批次保存入参。
 */
@Data
public class LegalReleaseSaveDTO {
    private Long releaseId;
    @NotBlank(message = "发布编码不能为空")
    private String releaseCode;
    @NotBlank(message = "发布标题不能为空")
    private String title;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveDate;
    private String description;
    private String status;
    private String remark;
}
