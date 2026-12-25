package com.cloudflow.crm.domain.vo.customer;

import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * CRM 客户高密度列表单接口聚合分页 VO（含筛选胶囊实时计数与区域选项）
 */
@Data
public class CrmCustomerPageVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private List<CrmCustomerListItemVO> items;
    private long total;
    private int pageNum;
    private int pageSize;
    private FilterCounts counts;
    private List<TerritoryOption> territories;

    @Data
    public static class FilterCounts implements Serializable {
        private static final long serialVersionUID = 1L;

        private long allCount;
        private long mineCount;
        private long keyCount;
        private long poolRiskCount;
        private long creditWarnCount;
        private long poolCount;
    }

    @Data
    public static class TerritoryOption implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long territoryId;
        private String territoryCode;
        private String territoryName;
    }
}
