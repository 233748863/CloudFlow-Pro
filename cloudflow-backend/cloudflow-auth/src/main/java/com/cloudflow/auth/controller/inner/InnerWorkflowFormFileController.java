package com.cloudflow.auth.controller.inner;

import com.cloudflow.auth.domain.SysFile;
import com.cloudflow.auth.domain.vo.InnerFileUploadVO;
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
}
