package com.cloudflow.oa.domain.vo;

import lombok.Data;

import java.util.List;

/**
 * 供应商详情抽屉聚合视图对象（单次请求返回完整档案与履约概览）
 */
@Data
public class SupplierDrawerVO {

    private SupplierVO supplier;
    private List<SupplierQualificationVO> qualifications;
    private List<SupplierScorecardVO> scorecards;
    private List<SupplierRfqSummaryVO> recentRfqs;
    private List<SupplierContractSummaryVO> recentContracts;
}
