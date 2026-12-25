package com.cloudflow.auth.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.domain.SysFile;
import com.cloudflow.auth.domain.dto.SysFileQueryDTO;
import com.cloudflow.auth.domain.dto.TenantStorageSummaryDTO;
import com.cloudflow.auth.domain.vo.SysFileVO;
import com.cloudflow.auth.domain.vo.SysFileWorkspaceVO;
import com.cloudflow.auth.service.ISysFileService;
import com.cloudflow.auth.service.ISysTenantService;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 文件管理 Controller（单接口聚合文件分页 + 租户存储配额汇总）。
 */
@RestController
@RequestMapping({"/system/files", "/system/file"})
@RequiredArgsConstructor
public class SysFileController {

    private final ISysFileService sysFileService;
    private final ISysTenantService sysTenantService;

    @PostMapping("/upload")
    @RepeatSubmit
    @SaCheckPermission("system:file:upload")
    public R<SysFileVO> upload(@RequestParam("file") MultipartFile file) {
        return R.ok(toVO(sysFileService.uploadFile(file)));
    }

    @GetMapping({"", "/list"})
    @SaCheckPermission("system:file:list")
    public R<PageResult<SysFileVO>> list(SysFileQueryDTO query, PageQuery pageQuery) {
        PageResult<SysFile> raw = sysFileService.selectFileList(toFilter(query), pageQuery);
        List<SysFileVO> items = raw.getItems().stream().map(this::toVO).toList();
        return R.ok(PageResult.of(items, raw.getTotal(), raw.getPageNum(), raw.getPageSize()));
    }

    @GetMapping("/workspace")
    @SaCheckPermission("system:file:list")
    public R<SysFileWorkspaceVO> workspace(SysFileQueryDTO query, PageQuery pageQuery) {
        PageResult<SysFile> raw = sysFileService.selectFileList(toFilter(query), pageQuery);
        List<SysFileVO> items = raw.getItems().stream().map(this::toVO).toList();
        PageResult<SysFileVO> page = PageResult.of(items, raw.getTotal(), raw.getPageNum(), raw.getPageSize());
        Long tenantId = UserContext.getTenantId();
        TenantStorageSummaryDTO summary = tenantId == null ? null : sysTenantService.getTenantStorageSummary(tenantId);
        return R.ok(SysFileWorkspaceVO.builder().page(page).storageSummary(summary).build());
    }

    @GetMapping("/access")
    @SaCheckPermission("system:file:list")
    public void access(@RequestParam("path") String path, HttpServletResponse response) {
        sysFileService.accessFile(path, response);
    }

    @GetMapping("/storage/summary")
    @SaCheckPermission("system:file:list")
    public R<TenantStorageSummaryDTO> getStorageSummary() {
        Long tenantId = UserContext.getTenantId();
        if (tenantId == null) {
            return R.fail("当前用户未绑定租户");
        }
        return R.ok(sysTenantService.getTenantStorageSummary(tenantId));
    }

    @GetMapping("/{fileId}/content")
    @SaCheckPermission("system:file:list")
    public void content(@PathVariable("fileId") Long fileId, HttpServletResponse response) {
        sysFileService.accessFileById(fileId, response);
    }

    @PostMapping("/storage/refresh")
    @RepeatSubmit
    @SaCheckPermission("system:file:edit")
    public R<TenantStorageSummaryDTO> refreshStorageSummary() {
        Long tenantId = UserContext.getTenantId();
        if (tenantId == null) {
            return R.fail("当前用户未绑定租户");
        }
        return R.ok(sysTenantService.refreshTenantStorageSummary(tenantId));
    }

    @DeleteMapping("/{fileIds}")
    @SaCheckPermission("system:file:remove")
    public R<Void> remove(@PathVariable("fileIds") Long[] fileIds) {
        sysFileService.deleteFileByIds(fileIds);
        return R.ok();
    }

    private SysFile toFilter(SysFileQueryDTO query) {
        SysFile filter = new SysFile();
        if (query != null) {
            filter.setFileName(query.getFileName());
            filter.setFileType(query.getFileType());
            filter.setStorageType(query.getStorageType());
            filter.setBizType(query.getBizType());
        }
        return filter;
    }

    private SysFileVO toVO(SysFile entity) {
        if (entity == null) {
            return null;
        }
        SysFileVO vo = new SysFileVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
