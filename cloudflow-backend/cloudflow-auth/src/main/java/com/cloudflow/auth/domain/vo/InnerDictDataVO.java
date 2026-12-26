package com.cloudflow.auth.domain.vo;

import lombok.Data;

@Data
public class InnerDictDataVO {
    private Long dictCode;
    private String dictType;
    private String dictValue;
    private String dictLabel;
    private Integer dictSort;
}
