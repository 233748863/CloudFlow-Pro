package com.cloudflow.crm.metadata.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 自定义字段索引列条件过滤命中记录 ID 集合返回 VO。
 */
@Data
public class CrmCustomFieldFilterResultVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String objectType;

    private Boolean filterApplied;

    private List<Long> matchedRecordIds;

    private Integer totalMatched;
}
