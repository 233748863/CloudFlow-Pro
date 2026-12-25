package com.cloudflow.crm.domain.dto.customer;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import org.apache.ibatis.type.Alias;

/**
 * CRM 客户高密度分页查询入参（GET /crm/customers）
 */
@Data
@Alias("CrmCustomerViewQueryDTO")
public class CrmCustomerQueryDTO {

    /** 快捷视图：ALL | MINE | KEY | POOL_RISK | CREDIT_WARN | POOL */
    private String filterView = "ALL";
    private String keyword;
    private String levelCode;
    private String healthLevel;
    private Long territoryId;
    private String industry;
    private String orderBy;
    private String orderDirection;

    @Min(1)
    private Integer pageNum = 1;

    @Min(1)
    @Max(100)
    private Integer pageSize = 20;
}
