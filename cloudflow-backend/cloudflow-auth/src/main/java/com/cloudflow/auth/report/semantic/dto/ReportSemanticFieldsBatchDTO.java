package com.cloudflow.auth.report.semantic.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 批量保存数据集字段语义元数据请求体。
 */
@Data
public class ReportSemanticFieldsBatchDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    @Valid
    @NotEmpty(message = "请至少提交一个语义字段配置")
    private List<ReportSemanticFieldSaveDTO> fields;
}
