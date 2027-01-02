package com.cloudflow.oa.service.impl;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.utils.IpUtils;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.common.esign.EsignDocumentResult;
import com.cloudflow.common.esign.EsignOtpService;
import com.cloudflow.common.esign.EsignStampRequest;
import com.cloudflow.common.esign.EsignVerificationResult;
import com.cloudflow.common.esign.PdfCoordinateEsignEngine;
import com.cloudflow.oa.domain.OaContract;
import com.cloudflow.oa.domain.OaContractFulfilmentTerm;
import com.cloudflow.oa.mapper.OaContractFulfilmentTermMapper;
import com.cloudflow.oa.mapper.OaContractMapper;
import com.cloudflow.oa.service.IOaTraceEventService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * OA 业务合同原生电子签服务（OTP 意愿核验 + PDF 坐标盖章 + SHA-256 防篡改验真）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OaContractEsignService {

    private final OaContractMapper contracts;
    private final OaContractFulfilmentTermMapper terms;
    private final OaPrivateFileStorageService files;
    private final OaContractPerformanceService performance;
    private final IOaTraceEventService trace;
    private final PdfCoordinateEsignEngine esignEngine;
    private final EsignOtpService otpService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cloudflow.common.redis.metering.TenantUsageRecorder usageRecorder;

    public record OtpDispatchVO(String bizKey, String maskedContact, LocalDateTime expiresAt) { }

    public record ContractEsignRequest(
            String counterpartySignee,
            String otpCode,
            String sealLabel,
            Integer page,
            Float coordX,
            Float coordY,
            String signPlace,
            String signRemark) { }

    public record ContractEsignSummaryVO(
            Long contractId,
            String contractNo,
            String esignProvider,
            String esignTransactionId,
            String esignDocHash,
            String signedFileUrl,
            int stampedPage,
            LocalDateTime signedAt) { }

    @Audit(name = "发送OA合同电子签OTP验证码", highRisk = true)
    public OtpDispatchVO sendOtp(Long contractId, String contact) {
        OaContract contract = requireSignableContract(contractId);
        if (!StringUtils.hasText(contact)) {
            throw new IllegalArgumentException("签署方接收验证码的手机号或邮箱不能为空");
        }
        String bizKey = otpBizKey(contract.getTenantId(), contractId);
        EsignOtpService.OtpIssueResult issued = otpService.issueOtp(bizKey, contact.trim(), 300);
        log.info("OA合同电子签OTP已签发: contractId={}, contractNo={}, target={}",
                contractId, contract.getContractNo(), issued.maskedRecipient());
        trace.record(contract.getTenantId(), "CONTRACT", contractId, "CONTRACT_ESIGN", contractId,
                "ESIGN_OTP_SENT", "发送电子签验证码", "接收方：" + issued.maskedRecipient(),
                UserContext.getUserId(), OaRecordSupport.userName(), null);
        return new OtpDispatchVO(issued.bizKey(), issued.maskedRecipient(), issued.expiresAt());
    }

    @Audit(name = "执行OA合同电子签章与防篡改存证", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public ContractEsignSummaryVO executeEsign(Long contractId, ContractEsignRequest req, HttpServletRequest http) {
        if (req == null) {
            throw new IllegalArgumentException("电子签参数不能为空");
        }
        OaContract contract = requireSignableContract(contractId);
        String signee = OaRecordSupport.text(req.counterpartySignee(), 64, "对方签署人");
        String bizKey = otpBizKey(contract.getTenantId(), contractId);
        otpService.verifyAndConsumeOtp(bizKey, req.otpCode());

        List<OaContractFulfilmentTerm> termList = terms.selectActiveByContractId(contract.getTenantId(), contractId);
        byte[] basePdf = esignEngine.renderHtmlToBasePdf(buildContractHtml(contract, termList));

        String clientIp = http == null ? "127.0.0.1" : IpUtils.getIpAddr(http);
        EsignStampRequest stampReq = new EsignStampRequest();
        stampReq.setDocumentTitle(contract.getContractName());
        stampReq.setDocumentNo(contract.getContractNo());
        stampReq.setSignerName(signee);
        stampReq.setSignerRole("COUNTERPARTY");
        stampReq.setSealLabel(StringUtils.hasText(req.sealLabel()) ? req.sealLabel().trim() : "CLOUDFLOW CONTRACT SEAL");
        stampReq.setPage(req.page() == null ? 0 : req.page());
        stampReq.setCoordX(req.coordX() == null ? 360f : req.coordX());
        stampReq.setCoordY(req.coordY() == null ? 72f : req.coordY());
        stampReq.setSignIp(clientIp);
        stampReq.setOtpVerified(true);

        EsignDocumentResult stamped = esignEngine.stampAndHash(basePdf, stampReq);
        String pdfName = (StringUtils.hasText(contract.getContractNo()) ? contract.getContractNo() : "contract-" + contractId)
                + "-signed.pdf";
        OaPrivateFileStorageService.UploadedFile stored = files.storeGeneratedPdf(
                OaPrivateFileStorageService.Kind.CONTRACT_SIGNED, pdfName, stamped.getSignedPdfBytes());

        LocalDateTime signedAt = stamped.getSignedAt();
        contract.setSignedFlag(1);
        contract.setSignMethod("ESIGN");
        contract.setEsignProvider(stamped.getProvider());
        contract.setEsignTransactionId(stamped.getTransactionId());
        contract.setEsignDocHash(stamped.getDocumentSha256());
        contract.setSignedFileUrl(stored.reference());
        contract.setOurSigneeId(UserContext.getUserId());
        contract.setOurSigneeName(OaRecordSupport.userName());
        contract.setOurSignTime(signedAt);
        contract.setOurSignIp(clientIp);
        contract.setCounterpartySignee(signee);
        contract.setCounterpartySignTime(signedAt);
        if (StringUtils.hasText(req.signPlace())) {
            contract.setSignPlace(OaRecordSupport.text(req.signPlace(), 200, "签署地点"));
        }
        if (StringUtils.hasText(req.signRemark())) {
            contract.setSignRemark(OaRecordSupport.text(req.signRemark(), 500, "签署备注"));
        }
        OaRecordSupport.touch(contract);
        OaRecordSupport.saved(contracts.updateById(contract));
        trace.record(contract.getTenantId(), "CONTRACT", contractId, "CONTRACT_ESIGN", contractId,
                "CONTRACT_ESIGNED", "电子签章完成",
                "流水号=" + stamped.getTransactionId() + "，SHA256=" + stamped.getDocumentSha256(),
                UserContext.getUserId(), OaRecordSupport.userName(), null);
        performance.synchronize(contractId);
        if (usageRecorder != null) {
            usageRecorder.increment(contract.getTenantId(),
                    com.cloudflow.common.redis.metering.TenantUsageRecorder.METRIC_ESIGN_ENVELOPES, 1L);
        }

        return new ContractEsignSummaryVO(
                contract.getContractId(),
                contract.getContractNo(),
                stamped.getProvider(),
                stamped.getTransactionId(),
                stamped.getDocumentSha256(),
                stored.reference(),
                stamped.getStampedPage(),
                signedAt);
    }

    public EsignVerificationResult verifyEsign(Long contractId) {
        OaContract contract = OaRecordSupport.active(contracts.selectById(contractId));
        DataScopeUtils.assertOwnership(contract, OaContract::getOwnerId, "合同");
        if (!Integer.valueOf(1).equals(contract.getSignedFlag())
                || !StringUtils.hasText(contract.getSignedFileUrl())
                || !StringUtils.hasText(contract.getEsignDocHash())) {
            EsignVerificationResult missing = new EsignVerificationResult();
            missing.setValid(false);
            missing.setMessage("该合同尚未通过原生电子签生成存证哈希");
            return missing;
        }
        byte[] pdfBytes = files.readBytes(OaPrivateFileStorageService.Kind.CONTRACT_SIGNED, contract.getSignedFileUrl());
        return esignEngine.verifyIntegrity(pdfBytes, contract.getEsignDocHash());
    }

    private OaContract requireSignableContract(Long contractId) {
        OaContract contract = OaRecordSupport.active(contracts.selectForUpdate(contractId, OaRecordSupport.tenantId()));
        DataScopeUtils.assertOwnership(contract, OaContract::getOwnerId, "合同");
        if (Integer.valueOf(1).equals(contract.getSignedFlag())) {
            throw new ServiceException("合同已完成签署，不可重复电子签章", 409);
        }
        if (!Set.of("APPROVED", "SEALING", "SEALED", "ACTIVE").contains(contract.getStatus())) {
            throw new IllegalArgumentException("合同审批通过后才能发起电子签章");
        }
        return contract;
    }

    public static String otpBizKey(Long tenantId, Long contractId) {
        return "OA_CONTRACT:" + tenantId + ":" + contractId;
    }

    public static String buildContractHtml(OaContract contract, List<OaContractFulfilmentTerm> terms) {
        StringBuilder html = new StringBuilder();
        html.append("<html><head><meta charset=\"UTF-8\"/><style>")
                .append("body{font-family:sans-serif;font-size:12px;color:#111827;padding:28px;line-height:1.7;}")
                .append("h1{font-size:18px;border-bottom:2px solid #1f2937;padding-bottom:8px;}")
                .append(".box{border:1px solid #d1d5db;padding:12px;margin:12px 0;background:#f9fafb;}")
                .append("table{width:100%;border-collapse:collapse;margin-top:12px;}")
                .append("th,td{border:1px solid #d1d5db;padding:6px 8px;text-align:left;}")
                .append("</style></head><body>");
        html.append("<h1>COMMERCIAL CONTRACT / BUSINESS AGREEMENT</h1>");
        html.append("<div class=\"box\">")
                .append("Contract No: ").append(esc(contract.getContractNo())).append("<br/>")
                .append("Contract Name: ").append(esc(contract.getContractName())).append("<br/>")
                .append("Counterparty: ").append(esc(contract.getCounterpartyName())).append("<br/>")
                .append("Amount: ").append(contract.getAmount() == null ? "0.00" : contract.getAmount().toPlainString())
                .append(" ").append(esc(contract.getCurrency() == null ? "CNY" : contract.getCurrency())).append("<br/>")
                .append("Effective Period: ").append(contract.getStartDate() == null ? "-" : contract.getStartDate())
                .append(" to ").append(contract.getEndDate() == null ? "-" : contract.getEndDate())
                .append("</div>");
        if (terms != null && !terms.isEmpty()) {
            html.append("<h3>Fulfilment Terms</h3><table><thead><tr><th>No</th><th>Category</th><th>Requirement</th><th>Deadline</th></tr></thead><tbody>");
            for (OaContractFulfilmentTerm t : terms) {
                html.append("<tr><td>").append(t.getTermNo()).append("</td>")
                        .append("<td>").append(esc(t.getTermCategory())).append("</td>")
                        .append("<td>").append(esc(t.getRequirement())).append("</td>")
                        .append("<td>").append(t.getDeadlineDate() == null ? "-" : t.getDeadlineDate()).append("</td></tr>");
            }
            html.append("</tbody></table>");
        }
        html.append("<div style=\"height:120px;margin-top:24px;border-top:1px dashed #9ca3af;padding-top:12px;\">")
                .append("Electronic Signature &amp; Seal Area")
                .append("</div></body></html>");
        return html.toString();
    }

    private static String esc(String value) {
        if (value == null) {
            return "-";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
