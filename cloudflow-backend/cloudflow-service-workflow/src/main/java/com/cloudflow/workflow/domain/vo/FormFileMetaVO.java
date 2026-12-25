package com.cloudflow.workflow.domain.vo;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程表单字段附件元数据视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FormFileMetaVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String fileId;
    private String fileName;
    private Long size;
    private String extension;
    private String url;
}
