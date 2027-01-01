package com.cloudflow.crm.metadata.dto;

import jakarta.validation.Valid;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 视图结构化筛选条件 DSL 入参。
 */
@Data
public class ViewFilterDslDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 逻辑组合方式：AND / OR，默认 AND */
    private String logic;

    @Valid
    private List<ViewFilterConditionDTO> conditions;
}
