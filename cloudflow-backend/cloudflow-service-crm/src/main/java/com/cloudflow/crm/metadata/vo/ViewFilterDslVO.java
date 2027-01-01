package com.cloudflow.crm.metadata.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 视图筛选 DSL 返回 VO。
 */
@Data
public class ViewFilterDslVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String logic;

    private List<ViewFilterConditionVO> conditions;
}
