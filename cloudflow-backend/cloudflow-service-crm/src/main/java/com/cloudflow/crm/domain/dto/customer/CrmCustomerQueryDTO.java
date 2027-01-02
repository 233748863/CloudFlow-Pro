package com.cloudflow.crm.domain.dto.customer;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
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
    /** 自定义字段筛选条件 JSON（由服务端解析并下推到 SQL 分页前过滤，避免内存截断漏数） */
    private String customFilterJson;
    /** 服务端内部填充的自定义字段命中客户ID集合 */
    private List<Long> matchedCustomerIds;

    @Min(1)
    private Integer pageNum = 1;

    @Min(1)
    @Max(100)
    private Integer pageSize = 20;
}
