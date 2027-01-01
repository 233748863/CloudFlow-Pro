package com.cloudflow.crm.metadata.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 视图可见列配置返回 VO。
 */
@Data
public class ViewColumnConfigVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String columnKey;

    private Integer width;

    private Boolean visible;

    private Integer sortNo;
}
