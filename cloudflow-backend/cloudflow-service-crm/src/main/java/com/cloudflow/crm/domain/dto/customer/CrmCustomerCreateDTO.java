package com.cloudflow.crm.domain.dto.customer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新建客户请求入参 DTO（严禁在 Controller 暴露 CrmCustomer 实体）
 */
@Data
public class CrmCustomerCreateDTO {

    @NotBlank(message = "客户名称不能为空")
    @Size(max = 128, message = "客户名称长度不能超过128个字符")
    private String customerName;

    private String customerType;
    private String industry;
    private String levelCode;
    private String source;
    private String customerTags;
    private Long territoryId;
    private String phone;
    private String email;
    private String province;
    private String city;
    private String address;
    private String remark;
}
