package com.cloudflow.crm.metadata.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 自定义枚举字段选项展示 VO。
 */
@Data
public class CustomFieldOptionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String value;

    private String label;

    private String color;
}
