package com.cloudflow.oa.domain.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 供应商评分卡保存请求
 */
@Data
public class SupplierScorecardRequest {

    @NotNull
    @Valid
    private SupplierScorecardItemRequest scorecard;

    @NotEmpty
    @Valid
    private List<SupplierScoreCriteriaRequest> criteria;

    public SupplierScorecardDTO toDTO() {
        SupplierScorecardDTO dto = new SupplierScorecardDTO();
        dto.setScorecard(scorecard == null ? null : scorecard.toEntity());
        dto.setCriteria(criteria == null ? List.of() : criteria.stream().map(SupplierScoreCriteriaRequest::toEntity).toList());
        return dto;
    }
}
