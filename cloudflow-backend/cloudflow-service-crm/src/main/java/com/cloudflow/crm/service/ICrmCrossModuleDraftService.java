package com.cloudflow.crm.service;

import com.cloudflow.crm.service.remote.RemoteOaService;

/**
 * CRM 调 OA 的跨模块草稿 / 绑定 / 作废操作，统一收口。
 * 已移除绕过报价/商机的客户级裸建合同草稿入口（合同草稿只允许从已确认报价单或赢单商机生成）。
 */
public interface ICrmCrossModuleDraftService {

    Long createProjectDraft(Long customerId, RemoteOaService.ProjectDraftRequest request);

    boolean createBudgetDraft(Long customerId, RemoteOaService.BudgetDraftRequest request);

    boolean createInvoiceDraft(Long customerId, RemoteOaService.InvoiceDraftRequest request);

    boolean bindInvoice(Long customerId, Long invoiceId, RemoteOaService.InvoiceBindRequest request);

    boolean voidInvoice(Long customerId, Long invoiceId, String remark);

    boolean confirmReceivable(Long customerId, Long receivableId, Integer version);
}
