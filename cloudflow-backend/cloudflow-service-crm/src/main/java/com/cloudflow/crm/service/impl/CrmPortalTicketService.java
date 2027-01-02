package com.cloudflow.crm.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.PortalFileVO;
import com.cloudflow.common.core.domain.PortalTicketFile;
import com.cloudflow.common.core.domain.PortalTicketReplyRequest;
import com.cloudflow.common.core.domain.PortalTicketRequest;
import com.cloudflow.common.core.domain.PortalTicketVO;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.security.portal.PortalIdentity;
import com.cloudflow.common.security.portal.PortalTokens;
import com.cloudflow.crm.domain.CrmActivity;
import com.cloudflow.crm.domain.CrmCustomer;
import com.cloudflow.crm.domain.CrmServiceTicket;
import com.cloudflow.crm.mapper.CrmActivityMapper;
import com.cloudflow.crm.mapper.CrmPortalTicketMapper;
import com.cloudflow.crm.mapper.CrmServiceTicketMapper;
import com.cloudflow.crm.service.ICrmCustomerService;
import com.cloudflow.crm.service.remote.CrmAuthSupportHelper;
import com.cloudflow.crm.service.remote.RemoteAuthCrmClient;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CrmPortalTicketService {
    private final PortalTokens tokens;
    private final CrmPortalTicketMapper portal;
    private final CrmServiceTicketMapper tickets;
    private final CrmActivityMapper activities;
    private final CrmAuthSupportHelper authSupport;
    private final CrmSlaService sla;
    private final ICrmCustomerService customers;
    private final CrmAuditTrail audit;

    public PageResult<PortalTicketVO> list(String token, String keyword, String status, int pageNum, int pageSize) {
        PortalIdentity identity = identity(token, false);
        if (pageNum < 1 || pageNum > 1_000_000 || pageSize < 1 || pageSize > 100
                || keyword != null && keyword.length() > 100
                || status != null && !status.isBlank() && !CrmPortalTicketPolicy.PUBLIC_STATUSES.contains(status)) {
            throw new ServiceException("工单查询条件无效", 400);
        }
        return PageResult.build(portal.page(new Page<>(pageNum, pageSize), identity,
                keyword == null ? null : keyword.trim(), status));
    }

    public PortalTicketVO detail(String token, Long ticketId) {
        return detail(identity(token, false), ticketId);
    }

    public PortalTicketVO submission(String token, String requestKey) {
        PortalIdentity identity = identity(token, false);
        CrmServiceTicket existing = portal.byNumber(identity.tenantId(), CrmPortalTicketPolicy.number(identity, requestKey));
        if (existing == null || !Integer.valueOf(0).equals(existing.getDeleted())
                || !Objects.equals(existing.getPortalContactId(), identity.contactId())
                || !Objects.equals(existing.getCustomerId(), identity.customerId())) throw unavailable();
        return detail(identity, existing.getTicketId());
    }

    @Audit(name = "客户门户提交工单")
    @Transactional(rollbackFor = Exception.class)
    public PortalTicketVO create(String token, PortalTicketRequest request) {
        CrmPortalTicketPolicy.validate(request);
        PortalIdentity identity = identity(token, true);
        String number = CrmPortalTicketPolicy.number(identity, request.getRequestKey());
        CrmServiceTicket existing = portal.byNumber(identity.tenantId(), number);
        if (existing != null) {
            if (!Integer.valueOf(0).equals(existing.getDeleted()) || !Objects.equals(existing.getCustomerId(), identity.customerId())
                    || !Objects.equals(existing.getPortalContactId(), identity.contactId())
                    || !Objects.equals(existing.getTicketTitle(), request.getTitle())
                    || !Objects.equals(existing.getDescription(), request.getDescription())
                    || !Objects.equals(existing.getSeverity(), request.getSeverity())
                    || !Objects.equals(existing.getIssueType(), request.getIssueType())
                    || !ticketFiles(existing.getTicketId()).stream().map(PortalFileVO::getFileId).sorted().toList()
                        .equals(request.getFileIds())) {
                throw new ServiceException("该请求已使用且内容不同或工单已撤除，请核对原提交结果", 409);
            }
            return detail(identity, existing.getTicketId());
        }
        CrmCustomer customer = portal.customer(identity);
        if (customer == null) throw unauthenticated();
        CrmServiceTicket ticket = new CrmServiceTicket();
        CrmRecordSupport.create(ticket, "ticketId");
        ticket.setCreateBy("portal:" + identity.portalUserId());
        ticket.setUpdateBy(ticket.getCreateBy());
        ticket.setCustomerId(identity.customerId());
        ticket.setCustomerName(customer.getCustomerName());
        ticket.setPortalContactId(identity.contactId());
        ticket.setTicketNo(number);
        ticket.setTicketTitle(request.getTitle());
        ticket.setDescription(request.getDescription());
        ticket.setSeverity(request.getSeverity());
        ticket.setIssueType(request.getIssueType());
        ticket.setStatus("OPEN");
        if (customer.getOwnerId() != null) {
            ticket.setOwnerId(customer.getOwnerId());
            ticket.setOwnerName(customer.getOwnerName() != null && !customer.getOwnerName().isBlank()
                    ? customer.getOwnerName() : "专属客户经理");
        }
        ticket.setOpenedTime(LocalDateTime.now());
        sla.initialize(ticket);
        CrmRecordSupport.saved(tickets.insert(ticket));
        bind(identity, ticket.getTicketId(), request.getFileIds());
        customers.refreshHealth(identity.customerId());
        audit.record("PORTAL_TICKET_CREATED", ticket.getTicketId().toString(),
                ticket.getOwnerId() != null ? "客户提交工单，已自动路由至客户负责人" : "客户提交工单，等待管理员或客服分派", false);
        return detail(identity, ticket.getTicketId());
    }

    @Audit(name = "客户门户追问工单")
    @Transactional(rollbackFor = Exception.class)
    public PortalTicketVO reply(String token, Long ticketId, PortalTicketReplyRequest request) {
        if (request == null) throw new ServiceException("补充说明不能为空", 400);
        String content = CrmPortalTicketPolicy.text(request.getContent(), 1000, "补充说明");
        PortalIdentity identity = identity(token, true);
        if (ticketId == null || ticketId <= 0) throw unavailable();
        CrmServiceTicket ticket = portal.lockPortalTicket(identity, ticketId);
        if (ticket == null) throw unavailable();
        if ("CLOSED".equals(ticket.getStatus())) {
            throw new ServiceException("已关闭的工单无法继续追问，请新建工单", 409);
        }
        CrmCustomer customer = portal.customer(identity);
        LocalDateTime now = LocalDateTime.now();
        String portalActor = "portal:" + identity.portalUserId();

        CrmActivity activity = new CrmActivity();
        CrmRecordSupport.create(activity, "activityId");
        activity.setActivityNo(Localize.nextNo("HD"));
        activity.setActivityType("TASK");
        activity.setSubject("客户门户追问：" + ticket.getTicketNo());
        activity.setDescription(content);
        activity.setResultSummary(content);
        activity.setStatus("COMPLETED");
        activity.setPriority("MEDIUM");
        activity.setStartTime(now);
        activity.setEndTime(now);
        activity.setCompleteTime(now);
        activity.setAllDayFlag(0);
        activity.setDurationMinutes(0);
        activity.setOverdueFlag(0);
        activity.setBizType("TICKET");
        activity.setBizId(ticketId);
        activity.setCustomerId(ticket.getCustomerId());
        activity.setCustomerName(ticket.getCustomerName());
        activity.setOwnerId(ticket.getOwnerId() != null ? ticket.getOwnerId() : (customer == null ? null : customer.getOwnerId()));
        activity.setOwnerName(ticket.getOwnerName() != null ? ticket.getOwnerName() : "客户门户");
        activity.setDeptId(customer == null ? null : customer.getDeptId());
        activity.setCreateBy(portalActor);
        activity.setUpdateBy(portalActor);
        CrmRecordSupport.saved(activities.insert(activity));

        String previousStatus = ticket.getStatus();
        if ("RESOLVED".equals(previousStatus)) {
            ticket.setStatus("IN_PROGRESS");
            sla.change(ticket, previousStatus, ticket.getSeverity(), false);
        }
        ticket.setUpdateBy(portalActor);
        ticket.setUpdateTime(now);
        CrmRecordSupport.saved(tickets.updateById(ticket));
        audit.record("PORTAL_TICKET_REPLIED", ticketId.toString(),
                "RESOLVED".equals(previousStatus) ? "客户追问并重新置为处理中" : "客户追问补充说明", false);
        return detail(identity, ticketId);
    }

    @Audit(name = "客户门户确认关闭工单")
    @Transactional(rollbackFor = Exception.class)
    public PortalTicketVO confirmClose(String token, Long ticketId) {
        PortalIdentity identity = identity(token, true);
        if (ticketId == null || ticketId <= 0) throw unavailable();
        CrmServiceTicket ticket = portal.lockPortalTicket(identity, ticketId);
        if (ticket == null) throw unavailable();
        if (!"RESOLVED".equals(ticket.getStatus())) {
            throw new ServiceException("仅已解决的工单支持客户确认关闭", 409);
        }
        String previousStatus = ticket.getStatus();
        LocalDateTime now = LocalDateTime.now();
        ticket.setStatus("CLOSED");
        sla.change(ticket, previousStatus, ticket.getSeverity(), true);
        if (ticket.getResolvedTime() == null) {
            ticket.setResolvedTime(now);
        }
        ticket.setUpdateBy("portal:" + identity.portalUserId());
        ticket.setUpdateTime(now);
        CrmRecordSupport.saved(tickets.updateById(ticket));
        customers.refreshHealth(identity.customerId());
        audit.record("PORTAL_TICKET_CONFIRMED_CLOSE", ticketId.toString(), "客户确认关闭工单", false);
        return detail(identity, ticketId);
    }

    @Audit(name = "客户门户工单满意度评价(CSAT)")
    @Transactional(rollbackFor = Exception.class)
    public PortalTicketVO rateCsat(String token, Long ticketId, Integer score, String comment) {
        if (score == null || score < 1 || score > 5) {
            throw new ServiceException("满意度评分必须为 1 至 5 分", 400);
        }
        String normalizedComment = comment == null ? null : comment.trim();
        if (normalizedComment != null && normalizedComment.length() > 500) {
            throw new ServiceException("满意度评价不能超过500字", 400);
        }
        PortalIdentity identity = identity(token, true);
        if (ticketId == null || ticketId <= 0) throw unavailable();
        CrmServiceTicket ticket = portal.lockPortalTicket(identity, ticketId);
        if (ticket == null) throw unavailable();
        if (!"RESOLVED".equals(ticket.getStatus()) && !"CLOSED".equals(ticket.getStatus())) {
            throw new ServiceException("仅已解决或已关闭的工单支持提交满意度评价", 409);
        }
        LocalDateTime now = LocalDateTime.now();
        ticket.setCsatScore(score);
        ticket.setCsatComment(normalizedComment);
        ticket.setCsatTime(now);
        ticket.setUpdateBy("portal:" + identity.portalUserId());
        ticket.setUpdateTime(now);
        CrmRecordSupport.saved(tickets.updateById(ticket));
        customers.refreshHealth(identity.customerId());
        audit.record("PORTAL_TICKET_CSAT", ticketId.toString(), "客户提交CSAT评分=" + score, false);
        return detail(identity, ticketId);
    }

    public PortalTicketFile file(String token, Long ticketId, Long fileId) {
        PortalIdentity identity = identity(token, false);
        PortalTicketVO ticket = detail(identity, ticketId);
        PortalFileVO attachment = ticket.getAttachments().stream().filter(file -> Objects.equals(fileId, file.getFileId()))
                .findFirst().orElseThrow(CrmPortalTicketService::unavailable);
        return new PortalTicketFile(ticketId, attachment);
    }

    private PortalTicketVO detail(PortalIdentity identity, Long ticketId) {
        if (ticketId == null || ticketId <= 0) throw unavailable();
        PortalTicketVO ticket = portal.detail(identity, ticketId);
        if (ticket == null) throw unavailable();
        ticket.setAttachments(ticketFiles(ticketId));
        List<com.cloudflow.common.core.domain.PortalTicketMessageVO> messages = portal.ticketMessages(identity.tenantId(), ticketId);
        ticket.setMessages(messages == null ? List.of() : messages);
        return ticket;
    }

    private List<PortalFileVO> ticketFiles(Long ticketId) {
        RemoteAuthCrmClient.FileQueryRequest query = new RemoteAuthCrmClient.FileQueryRequest();
        query.setBizType(CrmPortalTicketPolicy.TICKET_FILES);
        query.setBizId(String.valueOf(ticketId));
        query.setAccessType("PRIVATE");
        query.setRequirePortalOwner(true);
        List<RemoteAuthCrmClient.FileInfo> files = authSupport.queryFiles(query);
        return files.stream()
                .filter(file -> file != null && file.getFileType() != null && file.getFileType().matches("^[a-z0-9]{1,10}$"))
                .sorted(Comparator.comparing(RemoteAuthCrmClient.FileInfo::getFileId))
                .map(file -> {
                    PortalFileVO vo = new PortalFileVO();
                    vo.setFileId(file.getFileId());
                    vo.setFileName(file.getFileName());
                    vo.setFileSize(file.getFileSize());
                    vo.setExtension(file.getFileType());
                    return vo;
                })
                .toList();
    }

    private void bind(PortalIdentity identity, Long ticketId, List<Long> fileIds) {
        if (fileIds.isEmpty()) return;
        for (Long fileId : fileIds) {
            RemoteAuthCrmClient.FileInfo file = authSupport.getFile(fileId);
            if (file == null
                    || !Objects.equals(identity.portalUserId(), file.getPortalOwnerId())
                    || !CrmPortalTicketPolicy.TEMPORARY_FILES.equals(file.getBizType())
                    || !"PRIVATE".equals(file.getAccessType())) {
                throw new ServiceException("附件不存在、已关联工单或不属于当前上传者，请重新核对", 409);
            }
        }
        RemoteAuthCrmClient.FileBindRequest bindRequest = new RemoteAuthCrmClient.FileBindRequest();
        bindRequest.setBizType(CrmPortalTicketPolicy.TICKET_FILES);
        bindRequest.setBizId(String.valueOf(ticketId));
        bindRequest.setFileIds(fileIds);
        bindRequest.setExpectedBizType(CrmPortalTicketPolicy.TEMPORARY_FILES);
        bindRequest.setPortalOwnerId(identity.portalUserId());
        bindRequest.setAccessType("PRIVATE");
        bindRequest.setOperatorName("portal:" + identity.portalUserId());
        if (authSupport.bindFiles(bindRequest) != fileIds.size()) {
            throw new ServiceException("附件状态已变化，请重新核对", 409);
        }
    }

    private PortalIdentity identity(String token, boolean lock) {
        PortalIdentity identity = tokens.verify(token);
        if (identity == null || !Objects.equals(identity.tenantId(), UserContext.getTenantId())) {
            throw unauthenticated();
        }
        RemoteAuthCrmClient.PortalIdentityInfo remote = authSupport.getPortalIdentity(identity.portalUserId());
        if (remote == null
                || !"ACTIVE".equals(remote.getStatus())
                || !Boolean.TRUE.equals(remote.getTenantActive())
                || !"CUSTOMER_CONTACT".equals(remote.getUserType())
                || !"CRM_CONTACT".equals(remote.getRefBizType())
                || !Objects.equals(remote.getTenantId(), identity.tenantId())
                || !Objects.equals(remote.getCustomerId(), identity.customerId())
                || !Objects.equals(remote.getContactId(), identity.contactId())
                || !Objects.equals(remote.getSessionVersion(), identity.sessionVersion())) {
            throw unauthenticated();
        }
        if (lock ? portal.lockActiveIdentity(identity) == null : !portal.activeIdentity(identity)) {
            throw unauthenticated();
        }
        return identity;
    }

    private static ServiceException unavailable() { return new ServiceException("工单或附件不存在或无权访问", 404); }
    private static ServiceException unauthenticated() { return new ServiceException("门户登录状态已失效，请重新登录", 401); }
}
