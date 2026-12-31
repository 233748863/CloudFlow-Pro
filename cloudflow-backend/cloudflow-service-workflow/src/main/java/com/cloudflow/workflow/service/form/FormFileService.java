package com.cloudflow.workflow.service.form;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.StorageCapacityError;
import com.cloudflow.common.core.utils.file.FileUploadUtils;
import com.cloudflow.workflow.client.RemoteWorkflowFormFileService;
import com.cloudflow.workflow.domain.dto.inner.RemoteFormFileModels;
import com.cloudflow.workflow.domain.vo.form.FormVos.FormFileMetaVO;
import com.cloudflow.workflow.exception.WorkflowException;
import feign.FeignException;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.cloud.client.circuitbreaker.NoFallbackAvailableException;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.http.ContentDisposition;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * 流程与表单附件及手写签名图片管理服务（统一存储于平台 sys_file，彻底废除死表 wf_task_attachment）。
 */
@Service
@RequiredArgsConstructor
public class FormFileService {

    private final RemoteWorkflowFormFileService storage;

    public FormFileMetaVO upload(MultipartFile file, String definitionId, String instanceId, String fieldPath) {
        if (file == null || file.isEmpty()) {
            throw WorkflowException.validationError("上传文件不能为空");
        }
        String safeField = sanitizeFieldPath(fieldPath);
        try {
            FileUploadUtils.validate(file, FileUploadUtils.DEFAULT_MAX_SIZE, null);
            R<Map<String, Object>> res = storage.upload(
                    file,
                    definitionId != null && !definitionId.isBlank() ? definitionId : "signature",
                    instanceId,
                    safeField);
            if (res == null || !res.isSuccess() || res.getData() == null || res.getData().get("fileId") == null) {
                throw new WorkflowException("FORM_FILE_UNAVAILABLE", "附件存储服务暂不可用", 503);
            }
            Map<String, Object> raw = res.getData();
            FormFileMetaVO vo = new FormFileMetaVO();
            vo.setFileId(String.valueOf(raw.get("fileId")));
            vo.setFileName(raw.get("fileName") != null ? String.valueOf(raw.get("fileName")) : file.getOriginalFilename());
            vo.setExtension(raw.get("extension") != null ? String.valueOf(raw.get("extension")) : "");
            vo.setSize(file.getSize());
            vo.setUrl("/api/workflow/v2/forms/files/" + vo.getFileId() + "/download");
            return vo;
        } catch (WorkflowException ex) {
            throw ex;
        } catch (FeignException | NoFallbackAvailableException ex) {
            Throwable cause = NestedExceptionUtils.getMostSpecificCause(ex);
            if (cause instanceof FeignException upstream
                    && StorageCapacityError.matches(upstream.status(), upstream.contentUTF8())) {
                throw StorageCapacityError.exception();
            }
            throw new WorkflowException("FORM_FILE_UNAVAILABLE", "附件存储服务暂不可用，请稍后重试", 503);
        } catch (Exception ex) {
            throw WorkflowException.validationError("附件格式或大小不符合安全校验要求: " + ex.getMessage());
        }
    }

    public FormFileMetaVO metadata(Long tenantId, Long fileId) {
        R<RemoteFormFileModels.FileMetaVO> res = storage.metadata(fileId, tenantId);
        RemoteFormFileModels.FileMetaVO meta = (res != null && res.isSuccess()) ? res.getData() : null;
        if (meta == null) {
            throw WorkflowException.permissionDenied("附件不存在或无权访问");
        }
        FormFileMetaVO vo = new FormFileMetaVO();
        vo.setFileId(String.valueOf(fileId));
        vo.setFileName(meta.getFileName());
        vo.setSize(meta.getSize());
        vo.setExtension(meta.getExtension());
        vo.setUrl("/api/workflow/v2/forms/files/" + fileId + "/download");
        return vo;
    }

    public void download(Long tenantId, Long fileId, HttpServletResponse response) {
        FormFileMetaVO meta = metadata(tenantId, fileId);
        try (feign.Response upstream = storage.content(fileId)) {
            if (upstream == null || upstream.status() != 200 || upstream.body() == null) {
                throw new WorkflowException("FORM_FILE_UNAVAILABLE", "附件内容暂不可用", 503);
            }
            response.setContentType("application/octet-stream");
            response.setHeader("Content-Disposition", ContentDisposition.attachment()
                    .filename(meta.getFileName() != null ? meta.getFileName() : ("file_" + fileId), StandardCharsets.UTF_8)
                    .build().toString());
            response.setHeader("Cache-Control", "private, no-store");
            response.setHeader("X-Content-Type-Options", "nosniff");
            try (InputStream in = upstream.body().asInputStream()) {
                in.transferTo(response.getOutputStream());
            }
        } catch (IOException | FeignException ex) {
            throw new WorkflowException("FORM_FILE_UNAVAILABLE", "下载附件失败: " + ex.getMessage(), 503);
        }
    }

    public void bindFilesToInstance(Long tenantId, String definitionId, String instanceId,
                                    String fieldPath, List<Long> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return;
        }
        RemoteFormFileModels.BindReq req = new RemoteFormFileModels.BindReq();
        req.setTenantId(tenantId);
        req.setDefinitionId(definitionId);
        req.setInstanceId(instanceId);
        req.setUserName(UserContext.getUserName());
        req.setFieldPath(sanitizeFieldPath(fieldPath));
        req.setFileIds(fileIds);
        storage.bind(req);
    }

    private String sanitizeFieldPath(String fieldPath) {
        if (fieldPath == null || fieldPath.isBlank()) {
            return "attachment";
        }
        String normalized = fieldPath.replaceAll("\\[\\d{1,3}\\]", "").trim();
        if (normalized.length() > 100 || !normalized.matches("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)?")) {
            return "attachment";
        }
        return normalized;
    }
}
