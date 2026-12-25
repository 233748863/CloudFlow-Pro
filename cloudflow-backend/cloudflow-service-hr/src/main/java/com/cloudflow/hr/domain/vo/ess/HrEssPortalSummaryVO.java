package com.cloudflow.hr.domain.vo.ess;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * HR 员工自助门户聚合 VO（首页一次拉齐：员工基本信息 / 假期余额 / 最新工资条 / 待签合同 / 证明进度 / 未读消息）。
 */
@Data
@Schema(name = "HrEssPortalSummaryVO", description = "HR 员工自助门户聚合 VO")
public class HrEssPortalSummaryVO {

    private HrEssEmployeeBlockVO employee;
    private List<HrEssLeaveBalanceVO> leaveBalances;
    private HrSalarySlipVO latestSlip;
    private List<HrEssPendingContractVO> pendingContracts;
    private List<HrCertificateRequestVO> recentCertificates;
    private List<HrEssUnreadMessageVO> unreadMessages;
    private Long unreadCount;
}
