package com.cloudflow.oa.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 项目只读聚合工作台视图对象（替代 ProjectCostResponseAdvice 反射抹除，显式按权限脱敏成本字段）。
 */
@Data
public class ProjectWorkspaceVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private ProjectVO project;
    private List<ProjectMemberVO> members = new ArrayList<>();
    private List<ProjectTaskVO> milestones = new ArrayList<>();
    private List<ProjectTaskVO> wbsTasks = new ArrayList<>();
    private List<ProjectTaskVO> tasks = new ArrayList<>();
    private List<ProjectDependencyVO> dependencies = new ArrayList<>();
    private List<ProjectRiskVO> risks = new ArrayList<>();
    private ProjectCostSummaryVO costSummary;
    private ProjectKpiVO kpi;
    private ProjectLinkSummaryVO linkSummary;
    private Integer baselineVersion;

    public static ProjectWorkspaceVO from(ProjectDetailVO detail, boolean canViewCost) {
        if (detail == null) {
            return null;
        }
        ProjectWorkspaceVO vo = new ProjectWorkspaceVO();
        vo.setProject(ProjectVO.from(detail.getProject(), canViewCost));
        vo.setMembers(detail.getMembers() == null ? List.of() : detail.getMembers().stream().map(ProjectMemberVO::from).toList());
        vo.setMilestones(detail.getMilestones() == null ? List.of() : detail.getMilestones().stream().map(ProjectTaskVO::from).toList());
        List<ProjectTaskVO> wbs = detail.getWbsTasks() == null ? List.of() : detail.getWbsTasks().stream().map(ProjectTaskVO::from).toList();
        vo.setWbsTasks(wbs);
        vo.setTasks(wbs);
        vo.setDependencies(detail.getDependencies() == null ? List.of() : detail.getDependencies().stream().map(ProjectDependencyVO::from).toList());
        vo.setRisks(detail.getRisks() == null ? List.of() : detail.getRisks().stream().map(ProjectRiskVO::from).toList());
        vo.setCostSummary(maskCostSummary(detail.getCostSummary(), canViewCost));
        vo.setKpi(maskKpi(detail.getKpi(), canViewCost));
        vo.setLinkSummary(detail.getLinkSummary());
        vo.setBaselineVersion(detail.getBaselineVersion());
        return vo;
    }

    public static ProjectCostSummaryVO maskCostSummary(ProjectCostSummaryVO source, boolean canViewCost) {
        if (source == null || canViewCost) {
            return source;
        }
        ProjectCostSummaryVO masked = new ProjectCostSummaryVO();
        masked.setProjectId(source.getProjectId());
        masked.setExpenseAmount(source.getExpenseAmount());
        masked.setPurchaseAmount(source.getPurchaseAmount());
        masked.setPaymentAmount(source.getPaymentAmount());
        masked.setTotalAmount(null);
        masked.setLaborAmount(null);
        masked.setOtherAmount(source.getOtherAmount());
        masked.setBillableAmount(source.getBillableAmount());
        masked.setBilledAmount(source.getBilledAmount());
        return masked;
    }

    private static ProjectKpiVO maskKpi(ProjectKpiVO source, boolean canViewCost) {
        if (source == null || canViewCost) {
            return source;
        }
        ProjectKpiVO masked = new ProjectKpiVO();
        org.springframework.beans.BeanUtils.copyProperties(source, masked);
        masked.setCostExecutionRate(null);
        return masked;
    }
}
