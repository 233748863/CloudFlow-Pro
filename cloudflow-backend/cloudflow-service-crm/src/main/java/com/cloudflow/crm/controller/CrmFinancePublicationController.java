package com.cloudflow.crm.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PortalFinanceAttachment;
import com.cloudflow.common.core.domain.PortalFinancePublicationVO;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.crm.domain.dto.CrmFinancePublicationConfirmDTO;
import com.cloudflow.crm.service.impl.CrmFinancePublicationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/receivable/{id}/portal-publication")
@RequiredArgsConstructor
public class CrmFinancePublicationController {
    private final CrmFinancePublicationService publication;
    private final ObjectMapper objectMapper;

    @GetMapping
    @SaCheckPermission("crm:portal-finance:manage")
    public R<PortalFinancePublicationVO> preview(@PathVariable Long id) {
        return R.ok(publication.preview(id));
    }

    @PutMapping
    @SysLog("核对财务公开状态")
    @SaCheckPermission("crm:portal-finance:manage")
    public R<PortalFinancePublicationVO> confirm(@PathVariable Long id,
            @RequestBody CrmFinancePublicationConfirmDTO body) {
        return R.ok(publication.confirm(id, objectMapper.valueToTree(body)));
    }

    @PostMapping(value = "/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RepeatSubmit
    @SysLog("上传财务公开票据")
    @SaCheckPermission("crm:portal-finance:manage")
    public R<PortalFinanceAttachment> upload(@PathVariable Long id, @RequestPart("file") MultipartFile file) {
        return R.ok(publication.upload(id, file));
    }
}
