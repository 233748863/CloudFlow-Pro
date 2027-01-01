package com.cloudflow.crm.metadata.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 批量读取多条业务记录自定义字段值矩阵的入参。
 */
@Data
public class CrmRecordFieldValuesBatchQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotEmpty(message = "记录ID集合不能为空")
    private List<Long> recordIds;
}
