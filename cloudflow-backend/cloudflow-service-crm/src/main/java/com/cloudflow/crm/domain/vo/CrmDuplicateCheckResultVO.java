package com.cloudflow.crm.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 线索/客户查重结果视图
 */
@Data
public class CrmDuplicateCheckResultVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private boolean hasExactDuplicate;
    private boolean hasFuzzyDuplicate;
    private List<DuplicateMatchItem> customerMatches = new ArrayList<>();
    private List<DuplicateMatchItem> leadMatches = new ArrayList<>();

    @Data
    public static class DuplicateMatchItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private String entityType;
        private Long id;
        private String code;
        private String name;
        private String ownerName;
        /** EXACT / FUZZY */
        private String matchType;
        private List<String> matchedFields = new ArrayList<>();
    }
}
