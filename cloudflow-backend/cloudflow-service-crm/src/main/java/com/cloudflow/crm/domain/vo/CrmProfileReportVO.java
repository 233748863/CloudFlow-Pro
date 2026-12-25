package com.cloudflow.crm.domain.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
public class CrmProfileReportVO {
    private Map<String, Long> funnel = new LinkedHashMap<>();
    private List<DistributionItemVO> distribution = new ArrayList<>();

    @Data
    public static class DistributionItemVO {
        private String name;
        private long leads;
        private long customers;
    }
}
