package com.cloudflow.crm.metadata.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 视图排序配置入参。
 */
@Data
public class ViewSortConfigDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String field;

    /** 排序方向：ASC / DESC */
    private String direction;
}
