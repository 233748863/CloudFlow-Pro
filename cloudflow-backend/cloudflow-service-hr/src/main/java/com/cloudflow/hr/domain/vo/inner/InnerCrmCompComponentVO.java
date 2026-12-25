package com.cloudflow.hr.domain.vo.inner;

import lombok.Data;

import java.io.Serializable;

/**
 * HR 供 CRM 内部查询的薪资项目强类型视图对象。
 */
@Data
public class InnerCrmCompComponentVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long componentId;
    private String componentCode;
    private String componentName;
    private String componentType;
    private Integer taxable;
    private Integer status;
}
