package com.cloudflow.crm.metadata.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 视图单条筛选条件返回 VO。
 */
@Data
public class ViewFilterConditionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String fieldKey;

    private String source;

    private String operator;

    private String value;

    private List<String> values;
}
