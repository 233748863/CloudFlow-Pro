package com.cloudflow.crm.metadata.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 保存单条业务记录的自定义字段值批量入参。
 */
@Data
public class CrmRecordFieldValuesSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "业务记录ID不能为空")
    private Long recordId;

    @NotNull(message = "自定义字段值列表不能为空")
    @Valid
    private List<CustomFieldValueItemDTO> values;

    /** 是否局部更新：false 时校验该对象全部启用中的必填自定义字段 */
    private Boolean partialUpdate;
}
