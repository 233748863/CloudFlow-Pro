package com.cloudflow.hr.service;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.common.tenant.quota.TenantQuotaService;
import com.cloudflow.hr.client.HrAuthReferenceClient;
import com.cloudflow.hr.client.dto.HrRemoteModels;
import com.cloudflow.hr.exception.HrBusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * 把 PDF/电子件落地到 sys_file（经由 auth 内部文件接口读写）。本期采用本地磁盘路径作为存储载体，
 * 通过配置 {@code cloudflow.hr.storage.local-dir} 切换实际目录。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HrFileStorage {

    private static final Set<String> PRIVATE_FILE_TYPES = Set.of(
            "HR_GRIEVANCE", "HR_GRIEVANCE_EVIDENCE", "HR_DISPUTE_EVIDENCE", "HR_LEAVE_PROOF",
            "HR_TAX_PROOF", "HR_ADVANCE_PROOF", "HR_REFERRAL_RESUME", "HR_EXIT_INTERVIEW",
            "HR_TRAINING_AGREEMENT", "HR_SEVERANCE_POLICY", "HR_SETTLEMENT_PROOF", "HR_ATTENDANCE_PHOTO");

    private final HrAuthReferenceClient authReferenceClient;
    private final TenantQuotaService tenantQuotas;

    @Value("${cloudflow.hr.storage.local-dir:${user.home}/.cloudflow/hr/files}")
    private String baseDir;

    /**
     * 保存字节流并写 sys_file 行。
     *
     * @return sys_file.file_id
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(byte[] bytes, String originalName, String fileType) {
        if (bytes == null || bytes.length == 0) {
            throw new HrBusinessException("INVALID_PARAMETER", "文件内容为空");
        }
        Long tenantId = currentTenantId();
        tenantQuotas.requireStorageCapacity(tenantId, bytes.length);
        String safeName = StringUtils.hasText(originalName) ? originalName : "unnamed.bin";
        LocalDate today = LocalDate.now();
        String subDir = today.format(DateTimeFormatter.ofPattern("yyyy/MM"));
        String stored = UUID.randomUUID().toString().replace("-", "") + suffix(safeName);
        Path dir = Paths.get(baseDir, subDir);
        Path target = dir.resolve(stored);
        registerRollbackCleanup(target);
        try {
            Files.createDirectories(dir);
            Files.write(target, bytes);
        } catch (IOException e) {
            throw new HrBusinessException("FILE_WRITE_FAILED", "写入文件失败：" + e.getMessage());
        }

        HrRemoteModels.FileInsertReq req = new HrRemoteModels.FileInsertReq();
        req.setTenantId(tenantId);
        req.setFileName(safeName);
        req.setFilePath(target.toString());
        // HR 本地文件均从授权业务入口读取，PRIVATE 记录不保存访问地址。
        req.setUrl("");
        req.setFileSize((long) bytes.length);
        req.setFileHash(com.cloudflow.common.core.file.FilePreviewContent.digest(bytes));
        req.setFileType(fileType);
        req.setCreateBy(currentUserName());
        req.setRemark("hr-pdf");
        R<Long> resp = authReferenceClient.insertFile(req);
        if (resp == null || !resp.isSuccess() || resp.getData() == null) {
            throw new HrBusinessException("FILE_WRITE_FAILED", "文件记录保存失败");
        }
        tenantQuotas.refreshStorage(tenantId);
        return resp.getData();
    }

    private void registerRollbackCleanup(Path target) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == TransactionSynchronization.STATUS_COMMITTED) return;
                try { Files.deleteIfExists(target); }
                catch (IOException failure) { log.warn("未提交人事文件清理失败：{}", failure.getClass().getSimpleName()); }
            }
        });
    }

    /**
     * 按 file_id 读取本地文件内容；找不到时抛业务异常。
     */
    public byte[] load(Long fileId) {
        HrRemoteModels.FileDetailVO meta = metadata(currentTenantId(), fileId);
        if (meta != null && PRIVATE_FILE_TYPES.contains(String.valueOf(meta.getFileType()))) {
            throw new HrBusinessException("FILE_ACCESS_DENIED", "私密附件须从对应业务入口读取");
        }
        return readFile(fileId, meta);
    }

    public byte[] loadPrivate(Long fileId, String purpose) {
        HrRemoteModels.FileDetailVO meta = metadata(currentTenantId(), fileId);
        if (meta == null || !Objects.equals(purpose, meta.getFileType())) {
            throw new HrBusinessException("FILE_ACCESS_DENIED", "文件不存在或用途不匹配");
        }
        return readFile(fileId, meta);
    }

    private byte[] readFile(Long fileId, HrRemoteModels.FileDetailVO meta) {
        if (fileId == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "file_id 不能为空");
        }
        String path = meta == null ? null : meta.getFilePath();
        if (!StringUtils.hasText(path)) {
            throw new HrBusinessException("FILE_NOT_FOUND", "文件不存在：" + fileId);
        }
        try {
            Path root = Paths.get(baseDir).toAbsolutePath().normalize().toRealPath();
            Path target = Paths.get(path).toAbsolutePath().normalize().toRealPath();
            if (!target.startsWith(root)) throw new HrBusinessException("FILE_ACCESS_DENIED", "文件不在允许的业务存储目录");
            return Files.readAllBytes(target);
        } catch (IOException e) {
            throw new HrBusinessException("FILE_READ_FAILED", "读取文件失败：" + e.getMessage());
        }
    }

    public String fileName(Long fileId, String fileType) {
        HrRemoteModels.FileDetailVO meta = metadata(currentTenantId(), fileId);
        if (meta == null || !Objects.equals(fileType, meta.getFileType())) {
            throw new HrBusinessException("FILE_ACCESS_DENIED", "文件不存在或用途不匹配");
        }
        return String.valueOf(meta.getFileName());
    }

    public HrRemoteModels.FileDetailVO metadata(Long tenantId, Long fileId) {
        if (tenantId == null || fileId == null) {
            return null;
        }
        R<HrRemoteModels.FileDetailVO> resp = authReferenceClient.getFileMetadata(fileId, tenantId);
        return resp != null && resp.isSuccess() ? resp.getData() : null;
    }

    public int countOwned(Long tenantId, String owner, String fileType, List<Long> fileIds) {
        if (tenantId == null || !StringUtils.hasText(owner) || fileIds == null || fileIds.isEmpty()) {
            return 0;
        }
        HrRemoteModels.FileCountOwnedReq req = new HrRemoteModels.FileCountOwnedReq();
        req.setTenantId(tenantId);
        req.setOwner(owner);
        req.setFileType(fileType);
        req.setFileIds(fileIds);
        R<Integer> resp = authReferenceClient.countOwnedFiles(req);
        return resp != null && resp.isSuccess() && resp.getData() != null ? resp.getData() : 0;
    }

    public int bind(HrRemoteModels.FileBindReq req) {
        R<Integer> resp = authReferenceClient.bindFile(req);
        return resp != null && resp.isSuccess() && resp.getData() != null ? resp.getData() : 0;
    }

    public int retire(Long tenantId, Long fileId, String fileType, String bizType, String bizId) {
        HrRemoteModels.FileRetireReq req = new HrRemoteModels.FileRetireReq();
        req.setTenantId(tenantId);
        req.setFileId(fileId);
        req.setFileType(fileType);
        req.setBizType(bizType);
        req.setBizId(bizId);
        R<Integer> resp = authReferenceClient.retireFile(req);
        return resp != null && resp.isSuccess() && resp.getData() != null ? resp.getData() : 0;
    }

    public List<HrRemoteModels.FileDetailVO> listByBiz(HrRemoteModels.FileBizQueryReq req) {
        R<List<HrRemoteModels.FileDetailVO>> resp = authReferenceClient.listFilesByBiz(req);
        return resp != null && resp.isSuccess() && resp.getData() != null ? resp.getData() : List.of();
    }

    public List<Long> matchIdsByHash(Long tenantId, String fileType, String fileHash, List<Long> fileIds) {
        if (tenantId == null || fileIds == null || fileIds.isEmpty()) {
            return List.of();
        }
        HrRemoteModels.FileHashMatchReq req = new HrRemoteModels.FileHashMatchReq();
        req.setTenantId(tenantId);
        req.setFileType(fileType);
        req.setFileHash(fileHash);
        req.setFileIds(fileIds);
        R<List<Long>> resp = authReferenceClient.matchFileIdsByHash(req);
        return resp != null && resp.isSuccess() && resp.getData() != null ? resp.getData() : List.of();
    }

    private long currentTenantId() {
        Long tid = TenantContext.getTenantId();
        if (tid != null) {
            return tid;
        }
        tid = UserContext.getTenantId();
        return tid == null ? 100000L : tid;
    }

    private String currentUserName() {
        return StringUtils.hasText(UserContext.getUserName()) ? UserContext.getUserName() : "system";
    }

    private String suffix(String name) {
        int idx = name.lastIndexOf('.');
        return idx >= 0 ? name.substring(idx) : "";
    }
}
