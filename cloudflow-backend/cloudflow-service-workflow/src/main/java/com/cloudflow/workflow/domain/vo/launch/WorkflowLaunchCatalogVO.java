package com.cloudflow.workflow.domain.vo.launch;

import com.cloudflow.workflow.domain.vo.ProcessCategoryVO;
import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 发起流程目录单接口聚合视图 VO（GET /launch-views/catalog）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowLaunchCatalogVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private List<ProcessCategoryVO> categories;
    private List<LaunchCatalogItemVO> definitions;
    private long totalDraftCount;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LaunchCatalogItemVO implements Serializable {
        private static final long serialVersionUID = 1L;

        private String definitionId;
        private String processKey;
        private String processName;
        private Integer version;
        private String formId;
        private Long categoryId;
        private String categoryName;
        private String category;
        private String tags;
        private String description;
        private boolean modelValid;
        private long draftCount;
    }
}
