package com.cloudflow.crm.metadata.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 视图排序配置返回 VO。
 */
@Data
public class ViewSortConfigVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String field;

    private String direction;
}
