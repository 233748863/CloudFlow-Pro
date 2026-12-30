package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaBudgetPlan;
import com.cloudflow.oa.domain.OaInvoice;
import com.cloudflow.oa.domain.OaProject;
import com.cloudflow.oa.domain.OaProjectDependency;
import com.cloudflow.oa.domain.OaProjectMember;
import com.cloudflow.oa.domain.OaProjectRisk;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OaProjectMapper extends BaseMapper<OaProject> {

    OaProject selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    Page<OaProject> selectProjectPage(Page<OaProject> page, @Param("query") OaProject query);

    OaProject selectBySource(@Param("sourceType") String sourceType, @Param("sourceId") Long sourceId);

    List<OaProjectMember> selectActiveMembersByProjectId(@Param("projectId") Long projectId);

    List<OaProjectDependency> selectActiveDependenciesByProjectId(@Param("projectId") Long projectId);

    List<OaProjectRisk> selectActiveRisksByProjectId(@Param("projectId") Long projectId);

    List<OaProjectRisk> selectOpenRisksByProjectId(@Param("projectId") Long projectId);

    int updateProjectMember(@Param("member") OaProjectMember member, @Param("tenantId") Long tenantId);

    int softDeleteProjectMembers(@Param("ids") List<Long> ids,
                                 @Param("tenantId") Long tenantId,
                                 @Param("updateBy") String updateBy,
                                 @Param("updateTime") LocalDateTime updateTime);

    int softDeleteProjectRisks(@Param("ids") List<Long> ids,
                               @Param("updateBy") String updateBy,
                               @Param("updateTime") LocalDateTime updateTime);

    int archiveProject(@Param("projectId") Long projectId,
                       @Param("updateBy") String updateBy,
                       @Param("updateTime") LocalDateTime updateTime);

    int updateRiskLevel(@Param("projectId") Long projectId,
                        @Param("riskLevel") String riskLevel,
                        @Param("updateBy") String updateBy,
                        @Param("updateTime") LocalDateTime updateTime);

    BigDecimal sumExpenseAmountByProjectId(@Param("projectId") Long projectId);

    BigDecimal sumPaymentAmountByProjectId(@Param("projectId") Long projectId);

    List<OaBudgetPlan> selectBudgetsByProjectId(@Param("projectId") Long projectId);

    List<OaInvoice> selectInvoicesByProjectLink(@Param("contractId") Long contractId,
                                                @Param("customerId") Long customerId);

    int bindInstance(@Param("projectId") Long projectId,
                     @Param("reservation") String reservation,
                     @Param("instanceId") String instanceId,
                     @Param("updateTime") LocalDateTime updateTime);

    int updateStatusByInstance(@Param("projectId") Long projectId,
                               @Param("instanceId") String instanceId,
                               @Param("status") String status,
                               @Param("updateBy") String updateBy,
                               @Param("updateTime") LocalDateTime updateTime);

    int updateAccountingTotals(@Param("projectId") Long projectId,
                               @Param("tenantId") Long tenantId,
                               @Param("version") Integer version,
                               @Param("nextVersion") Integer nextVersion,
                               @Param("laborCostAmount") BigDecimal laborCostAmount,
                               @Param("billableAmount") BigDecimal billableAmount,
                               @Param("purchaseCostAmount") BigDecimal purchaseCostAmount,
                               @Param("billedAmount") BigDecimal billedAmount,
                               @Param("actualHours") BigDecimal actualHours,
                               @Param("actualCostAmount") BigDecimal actualCostAmount,
                               @Param("grossMargin") BigDecimal grossMargin,
                               @Param("grossMarginRate") BigDecimal grossMarginRate,
                               @Param("updateBy") String updateBy,
                               @Param("updateTime") LocalDateTime updateTime);

    List<OaProject> selectActiveByTenantOrderById(@Param("tenantId") Long tenantId);

    int updateExecutionState(@Param("projectId") Long projectId,
                             @Param("status") String status,
                             @Param("progress") BigDecimal progress,
                             @Param("actualStartDate") LocalDate actualStartDate,
                             @Param("actualEndDate") LocalDate actualEndDate,
                             @Param("updateBy") String updateBy,
                             @Param("updateTime") LocalDateTime updateTime);
}
