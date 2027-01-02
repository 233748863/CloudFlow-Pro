package com.cloudflow.crm.controller.inner;

import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.PortalFinanceFile;
import com.cloudflow.common.core.domain.PortalFinanceVO;
import com.cloudflow.common.core.domain.PortalTicketFile;
import com.cloudflow.common.core.domain.PortalTicketReplyRequest;
import com.cloudflow.common.core.domain.PortalTicketRequest;
import com.cloudflow.common.core.domain.PortalTicketVO;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.security.annotation.Inner;
import com.cloudflow.common.security.portal.PortalContactSnapshot;
import com.cloudflow.common.security.portal.PortalTokens;
import com.cloudflow.crm.service.impl.CrmPortalContactService;
import com.cloudflow.crm.service.impl.CrmPortalTicketService;
import com.cloudflow.crm.service.impl.PortalFinanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/inner/crm/portal")
public class CrmPortalInnerController {
    private final CrmPortalContactService contactService;
    private final CrmPortalTicketService tickets;
    private final PortalFinanceService finance;

    // ==================== Portal Contacts ====================

    @Inner(allowedServices = "cloudflow-auth")
    @GetMapping("/visible-contact-ids")
    public R<List<Long>> visibleContactIds() {
        return R.ok(contactService.visibleContactIds());
    }

    @Inner(allowedServices = "cloudflow-auth")
    @GetMapping("/contacts")
    public R<PageResult<PortalContactSnapshot>> contacts(@RequestParam(required = false) String keyword, PageQuery pageQuery) {
        return R.ok(contactService.candidates(keyword, pageQuery));
    }

    @Inner(allowedServices = "cloudflow-auth")
    @GetMapping("/contacts/{id}/invitation")
    public R<PortalContactSnapshot> invitation(@PathVariable("id") Long id,
            @RequestParam(defaultValue = "true") boolean requireActive) {
        return R.ok(contactService.invitation(id, requireActive));
    }

    @Inner(allowedServices = "cloudflow-auth")
    @GetMapping("/contacts/{id}/identity")
    public R<PortalContactSnapshot> identity(@PathVariable("id") Long id, @RequestParam Long customerId) {
        return R.ok(contactService.identity(id, customerId));
    }

    // ==================== Portal Tickets ====================

    @GetMapping("/ticket/list")
    @Inner(allowedServices = "cloudflow-auth")
    public R<PageResult<PortalTicketVO>> listTickets(@RequestHeader(PortalTokens.HEADER) String token,
            @RequestParam(required = false) String keyword, @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(tickets.list(token, keyword, status, pageNum, pageSize));
    }

    @GetMapping("/ticket/{id}")
    @Inner(allowedServices = "cloudflow-auth")
    public R<PortalTicketVO> ticketDetail(@RequestHeader(PortalTokens.HEADER) String token, @PathVariable Long id) {
        return R.ok(tickets.detail(token, id));
    }

    @GetMapping("/ticket/submission/{requestKey}")
    @Inner(allowedServices = "cloudflow-auth")
    public R<PortalTicketVO> ticketSubmission(@RequestHeader(PortalTokens.HEADER) String token, @PathVariable String requestKey) {
        return R.ok(tickets.submission(token, requestKey));
    }

    @PostMapping("/ticket")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    public R<PortalTicketVO> createTicket(@RequestHeader(PortalTokens.HEADER) String token,
            @Valid @RequestBody PortalTicketRequest body) {
        return R.ok(tickets.create(token, body));
    }

    @PostMapping("/ticket/{ticketId}/reply")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    public R<PortalTicketVO> replyTicket(@RequestHeader(PortalTokens.HEADER) String token,
            @PathVariable("ticketId") Long ticketId,
            @Valid @RequestBody PortalTicketReplyRequest body) {
        return R.ok(tickets.reply(token, ticketId, body));
    }

    @PostMapping("/ticket/{ticketId}/confirm-close")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    public R<PortalTicketVO> confirmCloseTicket(@RequestHeader(PortalTokens.HEADER) String token,
            @PathVariable("ticketId") Long ticketId) {
        return R.ok(tickets.confirmClose(token, ticketId));
    }

    @PostMapping("/ticket/{ticketId}/csat")
    @Inner(allowedServices = "cloudflow-auth")
    @RepeatSubmit.Disabled
    public R<PortalTicketVO> rateTicketCsat(@RequestHeader(PortalTokens.HEADER) String token,
            @PathVariable("ticketId") Long ticketId,
            @RequestBody PortalTicketCsatBody body) {
        return R.ok(tickets.rateCsat(token, ticketId, body == null ? null : body.score(), body == null ? null : body.comment()));
    }

    public record PortalTicketCsatBody(Integer score, String comment) { }

    @GetMapping("/ticket/{id}/files/{fileId}")
    @Inner(allowedServices = "cloudflow-auth")
    public R<PortalTicketFile> ticketFile(@RequestHeader(PortalTokens.HEADER) String token,
            @PathVariable Long id, @PathVariable Long fileId) {
        return R.ok(tickets.file(token, id, fileId));
    }

    // ==================== Portal Finance ====================

    @Inner(allowedServices = "cloudflow-auth")
    @GetMapping("/finance/list")
    public R<PageResult<PortalFinanceVO>> listFinance(@RequestHeader(PortalTokens.HEADER) String token,
            @RequestParam(required = false) String keyword, @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(finance.list(token, keyword, pageNum, pageSize));
    }

    @Inner(allowedServices = "cloudflow-auth")
    @GetMapping("/finance/{id}")
    public R<PortalFinanceVO> financeDetail(@RequestHeader(PortalTokens.HEADER) String token, @PathVariable Long id) {
        return R.ok(finance.detail(token, id));
    }

    @Inner(allowedServices = "cloudflow-auth")
    @GetMapping("/finance/{id}/files/{fileId}")
    public R<PortalFinanceFile> financeFile(@RequestHeader(PortalTokens.HEADER) String token,
            @PathVariable Long id, @PathVariable Long fileId) {
        return R.ok(finance.file(token, id, fileId));
    }
}
