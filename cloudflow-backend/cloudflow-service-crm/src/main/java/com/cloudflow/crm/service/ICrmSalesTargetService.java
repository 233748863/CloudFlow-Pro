package com.cloudflow.crm.service;

import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.crm.domain.CrmSalesTarget;
import com.cloudflow.crm.domain.dto.CrmSalesTargetWriteDTO;
import com.cloudflow.crm.domain.vo.CrmSalesTargetPreviewVO;
import com.cloudflow.crm.domain.vo.CrmSalesTargetVO;
import java.util.List;

public interface ICrmSalesTargetService {
    PageResult<CrmSalesTargetVO> queryPage(CrmSalesTarget query, PageQuery pageQuery);
    CrmSalesTargetVO detail(Long id);
    CrmSalesTargetVO creation(String requestKey);
    CrmSalesTargetVO createSalesTarget(CrmSalesTargetWriteDTO request);
    CrmSalesTargetVO updateSalesTarget(CrmSalesTargetWriteDTO request);
    CrmSalesTargetPreviewVO preview(CrmSalesTargetWriteDTO request);
    void removeSalesTargets(List<Long> ids, List<Integer> versions);
}
