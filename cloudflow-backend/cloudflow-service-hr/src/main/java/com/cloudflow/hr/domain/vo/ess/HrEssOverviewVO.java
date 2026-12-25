package com.cloudflow.hr.domain.vo.ess;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 员工自助中心单请求聚合 BFF VO（GET /ess/overview）。
 */
@Data
@Schema(name = "HrEssOverviewVO", description = "员工自助中心聚合总览 VO")
public class HrEssOverviewVO {

    private HrEssEmployeeBlockVO employee;
    private List<HrEssLeaveBalanceVO> leaveBalances;
    private HrSalarySlipVO latestSlip;
    private List<HrSalarySlipVO> recentSlips;
    private List<HrEssPendingContractVO> pendingContracts;
    private List<HrCertificateRequestVO> recentCertificates;
    private List<HrEssUnreadMessageVO> unreadMessages;
    private long unreadCount;
    private int pointBalance;
    private int activeGrievanceCount;
    private int bankCardCount;
    private int familyMemberCount;
}
