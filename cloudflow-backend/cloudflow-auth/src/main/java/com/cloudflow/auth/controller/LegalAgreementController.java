package com.cloudflow.auth.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaIgnore;
import com.cloudflow.auth.domain.SysLegalRelease;
import com.cloudflow.auth.domain.dto.LegalReleaseSaveDTO;
import com.cloudflow.auth.domain.vo.LegalDocumentDetailVO;
import com.cloudflow.auth.domain.vo.LegalReleaseAdminVO;
import com.cloudflow.auth.domain.vo.LegalReleaseVO;
import com.cloudflow.auth.service.ILegalAgreementService;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class LegalAgreementController {

    private final ILegalAgreementService legalAgreementService;

    @GetMapping("/legal/public/active")
    @SaIgnore
    public R<LegalReleaseVO> active(@RequestParam(required = false) String tenantCode) {
        return R.ok(legalAgreementService.getActiveRelease(tenantCode));
    }

    @GetMapping("/legal/public/document")
    @SaIgnore
    public R<LegalDocumentDetailVO> document(
            @RequestParam(required = false) String tenantCode,
            @RequestParam String releaseCode,
            @RequestParam String docType) {
        return R.ok(legalAgreementService.getDocument(tenantCode, releaseCode, docType));
    }

    @GetMapping("/system/legal/releases")
    @SaCheckPermission("system:legal:list")
    public R<List<LegalReleaseAdminVO>> releases() {
        List<SysLegalRelease> list = legalAgreementService.list();
        List<LegalReleaseAdminVO> result = list.stream().map(this::toVO).toList();
        return R.ok(result);
    }

    @PostMapping("/system/legal/releases")
    @RepeatSubmit
    @SaCheckPermission("system:legal:add")
    public R<Void> addRelease(@Valid @RequestBody LegalReleaseSaveDTO dto) {
        SysLegalRelease release = toEntity(dto);
        release.setCreateTime(LocalDateTime.now());
        legalAgreementService.save(release);
        return R.ok();
    }

    @PutMapping("/system/legal/releases")
    @RepeatSubmit
    @SaCheckPermission("system:legal:edit")
    public R<Void> updateRelease(@Valid @RequestBody LegalReleaseSaveDTO dto) {
        SysLegalRelease release = toEntity(dto);
        release.setReleaseId(dto.getReleaseId());
        release.setUpdateTime(LocalDateTime.now());
        legalAgreementService.updateById(release);
        return R.ok();
    }

    private LegalReleaseAdminVO toVO(SysLegalRelease entity) {
        LegalReleaseAdminVO vo = new LegalReleaseAdminVO();
        vo.setReleaseId(entity.getReleaseId());
        vo.setTenantId(entity.getTenantId());
        vo.setReleaseCode(entity.getReleaseCode());
        vo.setTitle(entity.getTitle());
        vo.setEffectiveDate(entity.getEffectiveDate());
        vo.setDescription(entity.getDescription());
        vo.setStatus(entity.getStatus());
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateBy(entity.getUpdateBy());
        vo.setUpdateTime(entity.getUpdateTime());
        vo.setRemark(entity.getRemark());
        return vo;
    }

    private SysLegalRelease toEntity(LegalReleaseSaveDTO dto) {
        SysLegalRelease entity = new SysLegalRelease();
        entity.setReleaseCode(dto.getReleaseCode());
        entity.setTitle(dto.getTitle());
        entity.setEffectiveDate(dto.getEffectiveDate());
        entity.setDescription(dto.getDescription());
        entity.setStatus(dto.getStatus());
        entity.setRemark(dto.getRemark());
        return entity;
    }
}
