package com.cloudflow.crm.metadata.dto;

import jakarta.validation.Valid;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 基于自定义字段索引列过滤匹配业务记录 ID 集合的查询入参。
 */
@Data
public class CrmCustomFieldFilterQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 逻辑组合方式：AND / OR，默认 AND */
    private String logic;

    @Valid
    private List<ViewFilterConditionDTO> conditions;

    /** 可选候选记录ID集合，传入时仅在此集合范围内筛选 */
    private List<Long> candidateRecordIds;
}
