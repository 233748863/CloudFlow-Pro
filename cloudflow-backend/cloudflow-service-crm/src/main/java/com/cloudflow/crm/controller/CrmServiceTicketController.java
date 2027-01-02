package com.cloudflow.crm.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.crm.domain.CrmActivity;
import com.cloudflow.crm.domain.CrmServiceTicket;
import com.cloudflow.crm.domain.CrmSlaPolicy;
import com.cloudflow.crm.domain.dto.CrmPortalTicketCommands;
import com.cloudflow.crm.domain.dto.CrmServiceTicketQueryDTO;
import com.cloudflow.crm.domain.dto.CrmServiceTicketResolveDTO;
import com.cloudflow.crm.domain.dto.CrmServiceTicketSaveDTO;
import com.cloudflow.crm.domain.dto.CrmSlaPolicyRequest;
import com.cloudflow.crm.domain.dto.CrmSlaReportQuery;
import com.cloudflow.crm.domain.vo.CrmHolidayCalendarVO;
import com.cloudflow.crm.domain.vo.CrmActivityVO;
import com.cloudflow.crm.domain.vo.CrmServiceTicketVO;
import com.cloudflow.crm.domain.vo.CrmSlaPolicyVO;
import com.cloudflow.crm.domain.vo.CrmSlaPriorityVO;
import com.cloudflow.crm.mapper.CrmPortalTicketMapper;
import com.cloudflow.crm.service.ICrmCustomerService;
import com.cloudflow.crm.service.ICrmServiceTicketService;
import com.cloudflow.crm.service.impl.CrmPortalTicketManagement;
import com.cloudflow.crm.service.impl.CrmRecordSupport;
import com.cloudflow.crm.service.impl.CrmReferenceService;
import com.cloudflow.crm.service.impl.CrmSlaPolicyService;
import com.cloudflow.crm.service.impl.CrmSlaPriorityCatalog;
import com.cloudflow.crm.service.impl.CrmSlaReportService;
import com.cloudflow.crm.service.impl.CrmSlaService;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@SaCheckLogin
@RequiredArgsConstructor
public class CrmServiceTicketController {

    private final ICrmServiceTicketService crmServiceTicketService;
    private final ICrmCustomerService customerService;
    private final CrmPortalTicketManagement portalTickets;
    private final CrmSlaPolicyService slaPolicies;
    private final CrmSlaPriorityCatalog slaCatalog;
    private final CrmSlaService slaService;
    private final CrmSlaReportService slaReports;
    private final CrmReferenceService references;

    @GetMapping({"/ticket/list", "/service-ticket/list"})
    @SaCheckPermission("crm:ticket:list")
    public R<PageResult<CrmServiceTicketVO>> list(CrmServiceTicketQueryDTO query, PageQuery pageQuery) {
        PageResult<CrmServiceTicket> page = crmServiceTicketService.queryPage(query, pageQuery);
        List<CrmServiceTicketVO> rows = page.getItems().stream().map(CrmServiceTicketVO::from).toList();
        return R.ok(new PageResult<>(rows, page.getTotal(), page.getPageNum(), page.getPageSize()));
    }

    @GetMapping({"/ticket/{id}", "/service-ticket/{id}"})
    @SaCheckPermission("crm:ticket:list")
    public R<CrmServiceTicketVO> getInfo(@PathVariable("id") Long id) {
        try {
            return R.ok(CrmServiceTicketVO.from(crmServiceTicketService.getAccessibleTicket(id)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("新增CRM工单")
    @RepeatSubmit
    @PostMapping({"/ticket", "/service-ticket"})
    @SaCheckPermission("crm:ticket:add")
    public R<Void> add(@RequestBody CrmServiceTicketSaveDTO ticket) {
        try {
            return R.result(crmServiceTicketService.createTicket(ticket == null ? null : ticket.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改CRM工单")
    @PutMapping({"/ticket", "/service-ticket"})
    @SaCheckPermission("crm:ticket:edit")
    public R<Void> edit(@RequestBody CrmServiceTicketSaveDTO ticket) {
        try {
            return R.result(crmServiceTicketService.updateTicket(ticket == null ? null : ticket.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("解决CRM工单")
    @RepeatSubmit
    @PostMapping({"/ticket/{id}/resolve", "/service-ticket/{id}/resolve"})
    @SaCheckPermission("crm:ticket:resolve")
    public R<Void> resolve(@PathVariable("id") Long id, @RequestBody(required = false) CrmServiceTicketResolveDTO payload) {
        try {
            String solution = payload != null ? payload.getSolution() : null;
            boolean syncToPortal = payload != null && Boolean.TRUE.equals(payload.getSyncToPortal());
            return R.result(crmServiceTicketService.resolveTicket(id, solution, syncToPortal));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("关闭CRM工单")
    @RepeatSubmit
    @PostMapping({"/ticket/{id}/close", "/service-ticket/{id}/close"})
    @SaCheckPermission("crm:ticket:close")
    public R<Void> close(@PathVariable("id") Long id) {
        try {
            return R.result(crmServiceTicketService.closeTicket(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除CRM工单")
    @DeleteMapping({"/ticket/{ids}", "/service-ticket/{ids}"})
    @SaCheckPermission("crm:ticket:remove")
    public R<Void> remove(@PathVariable("ids") List<Long> ids) {
        for (Long id : ids) {
            CrmServiceTicket persisted;
            try {
                persisted = crmServiceTicketService.getAccessibleTicket(id);
            } catch (IllegalArgumentException e) {
                return R.fail(e.getMessage());
            }
            DataScopeUtils.assertOwnership(persisted, CrmServiceTicket::getOwnerId, "服务工单");
            crmServiceTicketService.removeById(id);
            customerService.refreshHealth(persisted.getCustomerId());
        }
        return R.ok();
    }

    @PostMapping({"/ticket/{id}/respond", "/service-ticket/{id}/respond"})
    @RepeatSubmit
    @SysLog("记录工单首次响应")
    @SaCheckPermission("crm:ticket:respond")
    public R<Void> respond(@PathVariable("id") Long id) {
        return R.result(crmServiceTicketService.respondTicket(id));
    }

    @GetMapping({"/ticket/{id}/notes", "/service-ticket/{id}/notes"})
    @SaCheckPermission("crm:ticket:list")
    public R<List<CrmActivityVO>> listNotes(@PathVariable("id") Long id) {
        return R.ok(crmServiceTicketService.listTicketNotes(id).stream().map(CrmActivityVO::from).toList());
    }

    @PostMapping({"/ticket/{id}/notes", "/service-ticket/{id}/notes"})
    @RepeatSubmit
    @SysLog("登记工单回复或内部协同备注")
    @SaCheckPermission("crm:ticket:edit")
    public R<CrmActivityVO> addNote(@PathVariable("id") Long id, @RequestBody TicketNoteRequest request) {
        boolean internalOnly = request != null && Boolean.TRUE.equals(request.internalOnly());
        return R.ok(CrmActivityVO.from(
                crmServiceTicketService.addTicketNote(id, request == null ? null : request.content(), internalOnly)));
    }

    @PostMapping({"/ticket/{id}/csat", "/service-ticket/{id}/csat"})
    @RepeatSubmit
    @SysLog("登记工单客户满意度(CSAT)")
    @SaCheckPermission("crm:ticket:edit")
    public R<CrmServiceTicketVO> recordCsat(@PathVariable("id") Long id, @RequestBody TicketCsatRequest request) {
        return R.ok(CrmServiceTicketVO.from(crmServiceTicketService.recordCsat(
                id,
                request == null ? null : request.score(),
                request == null ? null : request.comment())));
    }

    @GetMapping({"/ticket/macros", "/service-ticket/macros"})
    @SaCheckPermission("crm:ticket:list")
    public R<List<TicketMacro>> quickReplyMacros() {
        return R.ok(List.of(
                new TicketMacro("ACK", "初次受理确认", "您好，您的服务工单已受理，专属技术支持正在排查中，预计 30 分钟内给出阶段性反馈。"),
                new TicketMacro("NEED_LOG", "请补充复现日志", "您好，为加速定位问题，请提供问题发生的大致时间点、截图或错误码，感谢配合。"),
                new TicketMacro("REMOTE", "预约远程协助", "您好，该问题建议远程协助排查，请回复您方便接入的时段，我们将安排工程师连线处理。"),
                new TicketMacro("FIXED_VERIFY", "已修复请确认", "您好，相关问题已完成修复，烦请您在业务端验证确认；如无异常可点击确认关闭工单并给予评价。"),
                new TicketMacro("CLOSED_SURVEY", "结单满意度回访", "感谢您对我们服务的支持，本次工单已闭环，欢迎对本次服务进行 1-5 星满意度评分。")
        ));
    }

    // ==================== Portal Ticket Management ====================

    @GetMapping({"/ticket/{id}/portal-management", "/service-ticket/{id}/portal-management"})
    @SaCheckPermission("crm:ticket:list")
    public R<CrmPortalTicketManagement.View> portalView(@PathVariable("id") Long id) {
        return R.ok(portalTickets.view(id));
    }

    @GetMapping({"/ticket/{id}/handlers", "/service-ticket/{id}/handlers"})
    @SaCheckPermission("crm:ticket:edit")
    public R<PageResult<CrmPortalTicketMapper.Handler>> handlers(@PathVariable("id") Long id,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(portalTickets.handlers(id, keyword, pageNum, pageSize));
    }

    @PostMapping({"/ticket/{id}/assign", "/service-ticket/{id}/assign"})
    @SaCheckPermission("crm:ticket:edit")
    @RepeatSubmit
    @SysLog("分派客户门户工单")
    public R<CrmPortalTicketManagement.View> assign(@PathVariable("id") Long id,
            @Valid @RequestBody CrmPortalTicketCommands.Assignment body) {
        return R.ok(portalTickets.assign(id, body));
    }

    @PutMapping({"/ticket/{id}/portal-solution", "/service-ticket/{id}/portal-solution"})
    @SaCheckPermission("crm:portal:solution:publish")
    @SysLog(value = "发布或撤回客户工单方案", logParams = false)
    public R<CrmPortalTicketManagement.View> publishPortalSolution(@PathVariable("id") Long id,
            @Valid @RequestBody CrmPortalTicketCommands.Publication body) {
        return R.ok(portalTickets.publish(id, body));
    }

    @GetMapping({"/ticket/{id}/portal-files/{fileId}/content", "/service-ticket/{id}/portal-files/{fileId}/content"})
    @SaCheckPermission("crm:ticket:list")
    public void portalFileContent(@PathVariable("id") Long id, @PathVariable("fileId") Long fileId,
            HttpServletResponse response) {
        portalTickets.content(id, fileId, response);
    }

    // ==================== SLA Management ====================

    @GetMapping("/sla/calendars")
    @SaCheckPermission("crm:sla:list")
    public R<List<CrmHolidayCalendarVO>> calendars() {
        return R.ok(slaPolicies.listEnabledCalendars().stream().map(CrmHolidayCalendarVO::from).toList());
    }

    @GetMapping("/sla/policy/list")
    @SaCheckPermission("crm:sla:list")
    public R<PageResult<CrmSlaPolicyVO>> listSlaPolicies(PageQuery page) {
        PageResult<CrmSlaPolicy> result = slaPolicies.page(page);
        List<CrmSlaPolicyVO> rows = slaPolicies.toPolicyVos(result.getItems());
        return R.ok(new PageResult<>(rows, result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    @GetMapping("/sla/policies")
    @SaCheckPermission("crm:sla:list")
    public R<List<CrmSlaPolicyVO>> listSlaPoliciesFlat() {
        PageQuery page = new PageQuery();
        page.setPageNum(1);
        page.setPageSize(100);
        return R.ok(slaPolicies.toPolicyVos(slaPolicies.page(page).getItems()));
    }

    @GetMapping("/sla/policy/{id}")
    @SaCheckPermission("crm:sla:list")
    public R<CrmSlaPolicyRequest> slaPolicyDetail(@PathVariable("id") Long id) {
        return R.ok(slaPolicies.detail(id));
    }

    @GetMapping("/sla/priorities")
    @SaCheckPermission("crm:sla:list")
    public R<List<CrmSlaPriorityVO>> slaPriorities() {
        return R.ok(slaCatalog.defaults().stream().map(CrmSlaPriorityVO::from).toList());
    }

    @PostMapping({"/sla/policy", "/sla/policies"})
    @RepeatSubmit
    @SysLog("保存CRM服务等级策略")
    @SaCheckPermission("crm:sla:edit")
    public R<Long> saveSlaPolicy(@Valid @RequestBody CrmSlaPolicyRequest request) {
        return R.ok(slaPolicies.save(request));
    }

    @PutMapping("/sla/policies")
    @RepeatSubmit
    @SysLog("更新CRM服务等级策略")
    @SaCheckPermission("crm:sla:edit")
    public R<Long> updateSlaPolicy(@Valid @RequestBody CrmSlaPolicyRequest request) {
        return R.ok(slaPolicies.save(request));
    }

    @PostMapping("/sla/policy/{id}/disable")
    @RepeatSubmit
    @SysLog("停用CRM服务等级策略")
    @SaCheckPermission("crm:sla:edit")
    public R<Void> disableSlaPolicy(@PathVariable("id") Long id) {
        slaPolicies.disable(id);
        return R.ok();
    }

    @PostMapping("/sla/preview")
    @RepeatSubmit.Disabled
    @SaCheckPermission("crm:sla:list")
    public R<CrmServiceTicketVO> previewSla(@RequestBody Preview request) {
        references.customer(request.customerId());
        CrmServiceTicket ticket = new CrmServiceTicket();
        ticket.setCustomerId(request.customerId());
        ticket.setSeverity(CrmRecordSupport.code(request.severity(), "P4", CrmSlaPriorityCatalog.CODES, "工单优先级"));
        ticket.setOpenedTime(request.openedTime() == null ? LocalDateTime.now() : request.openedTime());
        ticket.setTicketNo("PREVIEW");
        ticket.setTicketTitle("SLA试算");
        ticket.setStatus("OPEN");
        slaService.initialize(ticket);
        return R.ok(CrmServiceTicketVO.from(ticket));
    }

    @GetMapping("/sla/report")
    @SaCheckPermission("crm:sla:report")
    public R<CrmSlaReportService.Report> slaReport(CrmSlaReportQuery query) {
        return R.ok(slaReports.report(query));
    }

    public record Preview(Long customerId, String severity,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime openedTime) { }

    public record TicketNoteRequest(String content, Boolean internalOnly) { }

    public record TicketCsatRequest(Integer score, String comment) { }

    public record TicketMacro(String code, String title, String content) { }
}
