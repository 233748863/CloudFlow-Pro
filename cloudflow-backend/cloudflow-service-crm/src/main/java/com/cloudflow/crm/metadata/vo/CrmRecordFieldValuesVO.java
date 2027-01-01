package com.cloudflow.crm.metadata.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 单条业务记录的全部自定义字段值聚合 VO。
 */
@Data
public class CrmRecordFieldValuesVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String objectType;

    private Long recordId;

    private List<CustomFieldValueItemVO> items;
}
