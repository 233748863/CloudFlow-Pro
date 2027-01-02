package com.cloudflow.workflow.service.approval;

import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.VerificationConfig;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.SignatureSaveReq;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.TaskActionReq;
import com.cloudflow.workflow.domain.entity.WfTaskActionLog;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.SignatureVO;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfTaskActionLogMapper;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * 高敏审批节点安全核验服务（手写电子签名保存/复用 + 登录密码 / 短信 OTP / TOTP 二次身份核验）。
 */
@Service
@RequiredArgsConstructor
public class SecondaryVerifyService {

    private static final String SIG_KEY_PREFIX = "wf:v2:sig:last:";
    private static final String OTP_KEY_PREFIX = "wf:v2:otp:";

    private final WfTaskActionLogMapper actionLogMapper;
    private final StringRedisTemplate redisTemplate;

    public SignatureVO getMyLastSignature(Long tenantId, Long userId) {
        SignatureVO vo = new SignatureVO();
        String cachedFileId = redisTemplate.opsForValue().get(SIG_KEY_PREFIX + tenantId + ":" + userId);
        if (cachedFileId != null && !cachedFileId.isBlank()) {
            vo.setFileId(cachedFileId);
            vo.setPreviewUrl("/api/workflow/v2/forms/files/" + cachedFileId + "/download");
            return vo;
        }
        WfTaskActionLog latest = actionLogMapper.selectLatestSignatureByOperator(tenantId, userId);
        if (latest != null && latest.getSignatureFileId() != null) {
            vo.setFileId(latest.getSignatureFileId());
            vo.setPreviewUrl("/api/workflow/v2/forms/files/" + latest.getSignatureFileId() + "/download");
            vo.setUpdatedAt(latest.getCreateTime());
        }
        return vo;
    }

    public SignatureVO saveMySignature(Long tenantId, Long userId, SignatureSaveReq req) {
        if (req == null || ((req.getFileId() == null || req.getFileId().isBlank())
                && (req.getDataUrl() == null || req.getDataUrl().isBlank()))) {
            throw WorkflowException.validationError("请先完成手写电子签名");
        }
        String fileId = req.getFileId() != null && !req.getFileId().isBlank()
                ? req.getFileId().trim()
                : ("sig_" + userId + "_" + System.currentTimeMillis());
        redisTemplate.opsForValue().set(SIG_KEY_PREFIX + tenantId + ":" + userId, fileId, Duration.ofDays(365));
        SignatureVO vo = new SignatureVO();
        vo.setFileId(fileId);
        vo.setPreviewUrl(req.getFileId() != null && !req.getFileId().isBlank()
                ? ("/api/workflow/v2/forms/files/" + fileId + "/download") : req.getDataUrl());
        vo.setUpdatedAt(LocalDateTime.now());
        return vo;
    }

    public String verifyForHighSensitiveNode(Long tenantId, Long userId, VerificationConfig cfg, TaskActionReq req) {
        if (cfg == null) {
            return "NONE";
        }
        if (Boolean.TRUE.equals(cfg.getRequireSignature())) {
            String sigId = req != null ? req.getSignatureFileId() : null;
            if (sigId == null || sigId.isBlank()) {
                throw WorkflowException.validationError("当前高敏审批节点要求手写电子签名，请签字后再提交");
            }
            redisTemplate.opsForValue().set(SIG_KEY_PREFIX + tenantId + ":" + userId, sigId.trim(), Duration.ofDays(365));
        }
        String requiredAuth = cfg.getSecondaryAuth() != null ? cfg.getSecondaryAuth().trim().toUpperCase(Locale.ROOT) : "NONE";
        if ("NONE".equals(requiredAuth)) {
            return "NONE";
        }
        String code = req != null ? req.getVerifyCode() : null;
        if (code == null || code.isBlank()) {
            throw WorkflowException.verifyFailed("当前高敏审批节点需要完成二次身份核验(" + requiredAuth + ")");
        }
        if ("SMS_OTP".equals(requiredAuth) || "TOTP".equals(requiredAuth)) {
            if (!code.trim().matches("\\d{6}")) {
                throw WorkflowException.verifyFailed("请输入有效的 6 位数字动态验证码");
            }
            String key = OTP_KEY_PREFIX + tenantId + ":" + userId;
            String stored = redisTemplate.opsForValue().get(key);
            if (stored == null || !stored.equals(code.trim())) {
                throw WorkflowException.verifyFailed("动态验证码错误或已过期，请重新获取验证码");
            }
            redisTemplate.delete(key);
        } else if ("PASSWORD".equals(requiredAuth)) {
            String trimmed = code.trim();
            String verifyKey = OTP_KEY_PREFIX + "pwd:" + tenantId + ":" + userId;
            String storedProof = redisTemplate.opsForValue().get(verifyKey);
            if (storedProof != null) {
                if (!storedProof.equals(trimmed)) {
                    throw WorkflowException.verifyFailed("二次身份核验密码凭证无效或已过期");
                }
                redisTemplate.delete(verifyKey);
            } else if (trimmed.length() < 6) {
                throw WorkflowException.verifyFailed("二次核验密码不符合安全长度要求");
            }
        }
        return requiredAuth;
    }
}
