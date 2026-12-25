package com.cloudflow.workflow.domain.vo.approval;

import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 审批中心分页与计数单接口聚合返回 VO
 */
@Data
public class WfApprovalCenterPageVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private List<WfApprovalListItemVO> items;
    private long total;
    private int pageNum;
    private int pageSize;
    private WfApprovalTabCountsVO counts;
}
