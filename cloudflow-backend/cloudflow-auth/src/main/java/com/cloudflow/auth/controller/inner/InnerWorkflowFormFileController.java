package com.cloudflow.auth.controller.inner;

import com.cloudflow.auth.domain.SysFile;
import com.cloudflow.auth.domain.dto.InnerWorkflowFormFileBindDTO;
import com.cloudflow.auth.domain.dto.InnerWorkflowOwnedFileQueryDTO;
import com.cloudflow.auth.domain.vo.InnerFileUploadVO;
import com.cloudflow.auth.domain.vo.InnerWorkflowFormFileVO;
import com.cloudflow.auth.mapper.SysFileMapper;
import com.cloudflow.auth.service.ISysFileService;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.security.annotation.Inner;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/inner/auth/workflow-form-files")
@RequiredArgsConstructor
public class InnerWorkflowFormFileController {
    private final ISysFileService files;
    private final SysFileMapper sysFileMapper;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Inner(allowedServices = "cloudflow-service-workflow")
    @RepeatSubmit.Disabled
    public R<InnerFileUploadVO> upload(@RequestPart("file") MultipartFile file,
                                       @RequestParam("definitionId") String definitionId,
                                       @RequestParam(value = "instanceId", required = false) String instanceId,
                                       @RequestParam("fieldPath") String fieldPath) {
        SysFile stored = files.uploadWorkflowFormFile(file, definitionId, instanceId, fieldPath);
        return R.ok(new InnerFileUploadVO(
                String.valueOf(stored.getFileId()),
                stored.getFileName(),
                stored.getFileSize(),
                stored.getFileType()));
    }

    @GetMapping("/{fileId}/content")
    @Inner(allowedServices = "cloudflow-service-workflow")
    public void content(@PathVariable("fileId") Long fileId, HttpServletResponse response) {
        files.copyWorkflowFormFile(fileId, response);
    }

    @GetMapping("/{fileId}/metadata")
    @Inner(allowedServices = "cloudflow-service-workflow")
    public R<InnerWorkflowFormFileVO> metadata(@PathVariable("fileId") Long fileId,
                                               @RequestParam("tenantId") Long tenantId) {
        return R.ok(sysFileMapper.selectWorkflowFormFile(tenantId, fileId));
    }

    @PostMapping("/owned")
    @Inner(allowedServices = "cloudflow-service-workflow")
    @RepeatSubmit.Disabled
    public R<InnerWorkflowFormFileVO> owned(@RequestBody InnerWorkflowOwnedFileQueryDTO query) {
        if (query == null || query.getTenantId() == null || query.getFileId() == null) {
            return R.ok(null);
        }
        return R.ok(sysFileMapper.selectWorkflowOwnedFormFile(
                query.getTenantId(), query.getUserName(), query.getFileId(),
                query.getDefinitionId(), query.getInstanceId(), query.getFieldPath()));
    }

    @PostMapping("/bind")
    @Inner(allowedServices = "cloudflow-service-workflow")
    @RepeatSubmit.Disabled
    public R<Integer> bind(@RequestBody InnerWorkflowFormFileBindDTO request) {
        if (request == null || request.getFileIds() == null || request.getFileIds().isEmpty()) {
            return R.ok(0);
        }
        int updated = sysFileMapper.bindWorkflowFormFiles(
                request.getTenantId(), request.getDefinitionId(), request.getInstanceId(),
                request.getUserName(), request.getFieldPath(), request.getFileIds());
        return R.ok(updated);
    }
}
