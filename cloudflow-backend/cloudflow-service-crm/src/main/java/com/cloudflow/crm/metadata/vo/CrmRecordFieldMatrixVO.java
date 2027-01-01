package com.cloudflow.crm.metadata.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 多条业务记录自定义字段值批量矩阵返回 VO。
 */
@Data
public class CrmRecordFieldMatrixVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String objectType;

    private List<CrmRecordFieldValuesVO> records;
}
