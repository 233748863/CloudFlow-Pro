package com.cloudflow.oa.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 合同详情抽屉单接口聚合视图对象。
 */
@Data
public class ContractDrawerVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private ContractVO contract;
    private List<ContractFulfilmentTermVO> fulfilmentTerms = new ArrayList<>();
    private OaContractPerformanceView performance;
    private ContractPortalPublicationVO portalPublication;
    private List<TraceEventVO> timeline = new ArrayList<>();
    private List<RiskAlertVO> risks = new ArrayList<>();
}
