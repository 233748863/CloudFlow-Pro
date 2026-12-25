package com.cloudflow.auth.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 表与字段配置详情。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CodegenDetailVO {
    private SysCodegenTableVO table;
    private List<SysCodegenColumnVO> columns;
}
