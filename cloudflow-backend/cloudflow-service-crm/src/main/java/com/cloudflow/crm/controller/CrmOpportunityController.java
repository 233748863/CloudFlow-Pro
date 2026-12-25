package com.cloudflow.crm.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.crm.domain.dto.CrmDealTeamRequest;
import com.cloudflow.crm.domain.dto.CrmOpportunityItemsRequest;
import com.cloudflow.crm.domain.dto.CrmOpportunityLossDTO;
import com.cloudflow.crm.domain.dto.CrmOpportunityQueryDTO;
import com.cloudflow.crm.domain.dto.CrmOpportunityReopenRequest;
import com.cloudflow.crm.domain.dto.CrmOpportunitySaveDTO;
import com.cloudflow.crm.domain.dto.CrmOpportunityStageUpdateDTO;
import com.cloudflow.crm.domain.dto.CrmOpportunityWinDTO;
import com.cloudflow.crm.domain.dto.CrmSalesStageRequest;
import com.cloudflow.crm.domain.vo.CrmDealTeamView;
import com.cloudflow.crm.domain.vo.CrmOpportunityBoardColumnVO;
import com.cloudflow.crm.domain.vo.CrmOpportunityItemsViewVO;
import com.cloudflow.crm.domain.vo.CrmOpportunityStageHistoryVO;
import com.cloudflow.crm.domain.vo.CrmOpportunityVO;
import com.cloudflow.crm.domain.vo.CrmSalesStageVO;
import com.cloudflow.crm.exception.CrmBusinessException;
import com.cloudflow.crm.mapper.CrmCommissionMapper.Filters;
import com.cloudflow.crm.mapper.CrmCommissionMapper.Row;
import com.cloudflow.crm.service.ICrmApprovalService;
import com.cloudflow.crm.service.ICrmOpportunityService;
import com.cloudflow.crm.service.deal.CrmCommissionService;
import com.cloudflow.crm.service.deal.CrmContractTeamService;
import com.cloudflow.crm.service.deal.CrmOpportunityTeamService;
import com.cloudflow.crm.service.deal.CrmQuoteTeamService;
import com.cloudflow.crm.service.deal.CrmReceivableTeamService;
import com.cloudflow.crm.service.opportunity.CrmOpportunityItemService;
import com.cloudflow.crm.service.opportunity.CrmOpportunityReopenService;
import com.cloudflow.crm.service.opportunity.CrmOpportunityStageService;
import com.cloudflow.crm.service.opportunity.CrmSalesStageService;
import com.cloudflow.crm.service.opportunity.CrmStageAnalysisService;
import com.cloudflow.crm.support.CrmControllerConverter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * CRM 商机、商机明细/阶段历史、销售阶段规则、销售分成团队与业绩分配控制器
 * （合并原 CrmOpportunityDetailController、CrmSalesStageController、CrmDealTeamController、CrmDealAllocationController）。
 */
@RestController
@SaCheckLogin
@RequiredArgsConstructor
public class CrmOpportunityController {

    private final ICrmOpportunityService crmOpportunityService;
    private final ICrmApprovalService crmApprovalService;
    private final CrmOpportunityItemService opportunityItemService;
    private final CrmOpportunityStageService opportunityStageService;
    private final CrmSalesStageService salesStageService;
    private final CrmStageAnalysisService stageAnalysisService;
    private final CrmOpportunityReopenService reopenService;
    private final CrmOpportunityTeamService opportunityTeamService;
    private final CrmQuoteTeamService quoteTeamService;
    private final CrmContractTeamService contractTeamService;
    private final CrmReceivableTeamService receivableTeamService;
    private final CrmCommissionService commissionService;

    @GetMapping("/opportunity/list")
    @SaCheckPermission("crm:opportunity:list")
    public R<PageResult<CrmOpportunityVO>> list(CrmOpportunityQueryDTO query, PageQuery pageQuery) {
        return R.ok(CrmControllerConverter.mapPage(
                crmOpportunityService.queryPage(CrmControllerConverter.toOpportunityQueryEntity(query), pageQuery),
                CrmControllerConverter::toOpportunityVO));
    }

    @GetMapping("/opportunity/{id}")
    @SaCheckPermission("crm:opportunity:list")
    public R<CrmOpportunityVO> getInfo(@PathVariable("id") Long id) {
        return R.ok(CrmControllerConverter.toOpportunityVO(crmOpportunityService.getAccessibleOpportunity(id)));
    }

    @GetMapping("/opportunity/board")
    @SaCheckPermission("crm:opportunity:list")
    public R<List<CrmOpportunityBoardColumnVO>> board() {
        return R.ok(crmOpportunityService.getBoard());
    }

    @SysLog("新增CRM商机")
    @RepeatSubmit
    @PostMapping("/opportunity")
    @SaCheckPermission("crm:opportunity:add")
    public R<Void> add(@RequestBody CrmOpportunitySaveDTO opportunity) {
        return R.result(crmOpportunityService.createOpportunity(CrmControllerConverter.toOpportunityEntity(opportunity)));
    }

    @SysLog("修改CRM商机")
    @PutMapping("/opportunity")
    @SaCheckPermission("crm:opportunity:edit")
    public R<Void> edit(@RequestBody CrmOpportunitySaveDTO opportunity) {
        return R.result(crmOpportunityService.updateOpportunity(CrmControllerConverter.toOpportunityEntity(opportunity)));
    }

    @SysLog("CRM商机赢单")
    @RepeatSubmit
    @PostMapping("/opportunity/{id}/win")
    @SaCheckPermission("crm:opportunity:win")
    public R<Void> win(@PathVariable("id") Long id, @RequestBody(required = false) CrmOpportunityWinDTO payload) {
        Long competitorId = payload == null ? null : payload.getCompetitorId();
        Integer version = payload == null ? null : payload.getVersion();
        return R.result(crmOpportunityService.winOpportunity(id, competitorId, version));
    }

    @SysLog("CRM商机输单")
    @RepeatSubmit
    @PostMapping({"/opportunity/{id}/lose", "/opportunity/{id}/lost"})
    @SaCheckPermission("crm:approval:opportunity-downgrade")
    public R<Long> lose(@PathVariable("id") Long id, @Valid @RequestBody CrmOpportunityLossDTO payload) {
        return R.ok(crmApprovalService.submitOpportunityDowngrade(
                id, "CLOSE", null, payload.getComment(), payload.getReasons(), payload.getVersion()));
    }

    @SysLog("更新CRM商机阶段")
    @PutMapping("/opportunity/stage")
    @SaCheckPermission("crm:opportunity:edit")
    public R<Void> updateStage(@RequestBody CrmOpportunityStageUpdateDTO request) {
        return R.result(crmOpportunityService.updateStage(request.getOpportunityId(), request.getStage(), request.getVersion()));
    }

    @SysLog("更新CRM商机阶段")
    @PutMapping({"/opportunity/{id}/stage", "/opportunity/{id}/advance"})
    @SaCheckPermission("crm:opportunity:edit")
    public R<Void> advanceStage(@PathVariable("id") Long id, @RequestBody CrmOpportunityStageUpdateDTO request) {
        String stage = request == null ? null : request.getStage();
        Integer version = request == null ? null : request.getVersion();
        return R.result(crmOpportunityService.updateStage(id, stage, version));
    }

    @SysLog("CRM商机生成项目草稿")
    @RepeatSubmit
    @PostMapping("/opportunity/{id}/project-draft")
    @SaCheckPermission("crm:project:draft")
    public R<Long> createProjectDraft(@PathVariable("id") Long id) {
        try {
            return R.ok(crmOpportunityService.createProjectDraft(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除CRM商机")
    @DeleteMapping("/opportunity/{ids}")
    @SaCheckPermission("crm:opportunity:remove")
    public R<Void> remove(@PathVariable("ids") List<Long> ids) {
        for (Long id : ids) {
            try {
                crmOpportunityService.getAccessibleOpportunity(id);
            } catch (IllegalArgumentException e) {
                return R.fail(e.getMessage());
            }
        }
        crmOpportunityService.removeBatchByIds(ids);
        return R.ok();
    }

    @GetMapping("/opportunity/{id}/stage-reopen")
    @SaCheckPermission("crm:opportunity:stage-reopen")
    public R<CrmOpportunityReopenService.View> inspectReopen(@PathVariable("id") Long id) {
        return R.ok(reopenService.inspect(id));
    }

    @PostMapping("/opportunity/{id}/stage-reopen")
    @SysLog("恢复终态商机并冲减原赢单业绩")
    @RepeatSubmit
    @SaCheckPermission("crm:opportunity:stage-reopen")
    public R<CrmOpportunityReopenService.Receipt> restore(@PathVariable("id") Long id,
                                                          @RequestBody CrmOpportunityReopenRequest request) {
        return R.ok(reopenService.restore(id, request));
    }

    @GetMapping("/opportunity/stage-analysis")
    @SaCheckPermission("crm:opportunity:stage-analysis")
    public R<CrmStageAnalysisService.Report> stageAnalysis(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) String currency,
            @RequestParam(required = false) Long ownerId) {
        return R.ok(stageAnalysisService.report(startDate, endDate, currency, ownerId));
    }

    @GetMapping("/opportunity/stage-options")
    @SaCheckPermission("crm:opportunity:list")
    public R<List<CrmSalesStageVO>> stageOptions() {
        return R.ok(CrmControllerConverter.mapList(
                salesStageService.options(),
                CrmControllerConverter::toSalesStageVO));
    }

    @GetMapping("/opportunity/{id}/items")
    @SaCheckPermission("crm:opportunity:list")
    public R<CrmOpportunityItemsViewVO> items(@PathVariable("id") Long id) {
        return R.ok(CrmControllerConverter.toOpportunityItemsViewVO(opportunityItemService.list(id)));
    }

    @PutMapping("/opportunity/{id}/items")
    @SysLog("保存商机产品明细")
    @RepeatSubmit
    @SaCheckPermission("crm:opportunity:items")
    public R<CrmOpportunityItemsViewVO> saveItems(@PathVariable("id") Long id,
                                                  @RequestBody CrmOpportunityItemsRequest request) {
        return R.ok(CrmControllerConverter.toOpportunityItemsViewVO(opportunityItemService.save(id, request)));
    }

    @GetMapping("/opportunity/{id}/stage-history")
    @SaCheckPermission("crm:opportunity:list")
    public R<PageResult<CrmOpportunityStageHistoryVO>> stageHistory(@PathVariable("id") Long id, PageQuery page) {
        return R.ok(CrmControllerConverter.mapPage(
                opportunityStageService.history(id, page),
                CrmControllerConverter::toOpportunityStageHistoryVO));
    }

    @GetMapping("/sales-stage/list")
    @SaCheckPermission("crm:sales-stage:list")
    public R<List<CrmSalesStageVO>> listSalesStages() {
        return R.ok(CrmControllerConverter.mapList(
                salesStageService.list(),
                CrmControllerConverter::toSalesStageVO));
    }

    @PostMapping("/sales-stage")
    @SysLog("新增销售阶段规则")
    @RepeatSubmit
    @SaCheckPermission("crm:sales-stage:manage")
    public R<CrmSalesStageVO> addSalesStage(@RequestBody CrmSalesStageRequest request) {
        if (request.stageId() != null) {
            throw new IllegalArgumentException("新增阶段不能指定ID");
        }
        return R.ok(CrmControllerConverter.toSalesStageVO(salesStageService.save(request)));
    }

    @PutMapping("/sales-stage")
    @SysLog("修改销售阶段规则")
    @RepeatSubmit
    @SaCheckPermission("crm:sales-stage:manage")
    public R<CrmSalesStageVO> updateSalesStage(@RequestBody CrmSalesStageRequest request) {
        if (request.stageId() == null) {
            throw new IllegalArgumentException("修改阶段必须指定ID");
        }
        return R.ok(CrmControllerConverter.toSalesStageVO(salesStageService.save(request)));
    }

    @GetMapping("/deal-team/{bizType}/{id}")
    @SaCheckPermission("crm:deal-team:query")
    public R<CrmDealTeamView> getDealTeam(@PathVariable("bizType") String bizType,
                                          @PathVariable("id") Long id,
                                          @RequestParam(required = false) Integer teamVersion) {
        requireSupportedBizType(bizType);
        if ("RECEIVABLE".equals(bizType)) {
            return R.ok(receivableTeamService.read(id, teamVersion));
        }
        if ("CONTRACT".equals(bizType)) {
            return R.ok(contractTeamService.read(id, teamVersion));
        }
        if ("QUOTE".equals(bizType)) {
            return R.ok(quoteTeamService.read(id, teamVersion));
        }
        return R.ok(opportunityTeamService.read(id, teamVersion));
    }

    @PutMapping("/deal-team/{bizType}/{id}")
    @SaCheckPermission("crm:deal-team:manage")
    @RepeatSubmit
    @SysLog("维护销售分成团队")
    public R<CrmDealTeamView> updateDealTeam(@PathVariable("bizType") String bizType,
                                             @PathVariable("id") Long id,
                                             @RequestBody CrmDealTeamRequest request) {
        requireSupportedBizType(bizType);
        if ("RECEIVABLE".equals(bizType)) {
            return R.ok(receivableTeamService.save(id, request));
        }
        if ("CONTRACT".equals(bizType)) {
            return R.ok(contractTeamService.save(id, request));
        }
        if ("QUOTE".equals(bizType)) {
            return R.ok(quoteTeamService.save(id, request));
        }
        return R.ok(opportunityTeamService.save(id, request));
    }

    @GetMapping("/deal-allocation/list")
    @SaCheckPermission("crm:deal-allocation:list")
    public R<PageResult<Row>> listDealAllocations(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) String currency,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String bizType,
            @RequestParam(required = false) Long bizId,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok(PageResult.build(commissionService.list(
                new Filters(startDate, endDate, currency, eventType, bizType, bizId),
                pageNum,
                pageSize)));
    }

    private void requireSupportedBizType(String bizType) {
        String permission = switch (bizType) {
            case "OPPORTUNITY" -> "crm:opportunity:list";
            case "QUOTE" -> "crm:quote:list";
            case "CONTRACT" -> "oa:contract:list";
            case "RECEIVABLE" -> "crm:receivable:list";
            default -> throw new CrmBusinessException("业务团队类型无效");
        };
        StpUtil.checkPermission(permission);
    }
}
