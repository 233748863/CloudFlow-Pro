package com.cloudflow.auth.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.domain.SysPrintTemplate;
import com.cloudflow.auth.domain.dto.PrintPreviewRequestDTO;
import com.cloudflow.auth.domain.dto.PrintTemplateDTO;
import com.cloudflow.auth.domain.vo.SysPrintTemplateVO;
import com.cloudflow.auth.service.SysPrintService;
import com.cloudflow.auth.service.SysPrintTemplateService;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/system/print/templates", "/system/print/template"})
@RequiredArgsConstructor
public class SysPrintTemplateController {
    private final SysPrintTemplateService service;
    private final SysPrintService printing;

    @PostMapping("/{id}/preview")
    @SaCheckPermission("system:print:template:list")
    @RepeatSubmit.Disabled
    @SysLog(value = "打印模板示例预览", logParams = false)
    public ResponseEntity<byte[]> preview(@PathVariable("id") Long id,
                                          @RequestBody(required = false) PrintPreviewRequestDTO request,
                                          @RequestParam(required = false) String outputFormat) {
        Map<String, Object> variables = request == null || request.getVariables() == null
                ? Collections.emptyMap() : request.getVariables();
        return SysPrintController.response(printing.preview(id, variables, outputFormat));
    }

    @GetMapping({"", "/list"})
    @SaCheckPermission("system:print:template:list")
    public R<PageResult<SysPrintTemplateVO>> list(
            @RequestParam(required = false) String templateCode,
            @RequestParam(required = false) String bizType,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        PageResult<SysPrintTemplate> raw = service.list(templateCode, bizType, status, pageNum, pageSize);
        List<SysPrintTemplateVO> items = raw.getItems().stream().map(this::toVO).toList();
        return R.ok(PageResult.of(items, raw.getTotal(), raw.getPageNum(), raw.getPageSize()));
    }

    @GetMapping("/{id}")
    @SaCheckPermission("system:print:template:list")
    public R<SysPrintTemplateVO> detail(@PathVariable("id") Long id) {
        return R.ok(toVO(service.detail(id)));
    }

    @GetMapping("/{id}/file")
    @SaCheckPermission("system:print:template:list")
    public void download(@PathVariable("id") Long id, HttpServletResponse response) {
        service.download(id, response);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @SaCheckPermission("system:print:template:edit")
    @RepeatSubmit
    @SysLog("新增打印模板")
    public R<SysPrintTemplateVO> add(@RequestPart("template") @Valid PrintTemplateDTO template,
                                     @RequestPart(value = "file", required = false) MultipartFile file) {
        return R.ok(toVO(service.save(template, file, true)));
    }

    @PutMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @SaCheckPermission("system:print:template:edit")
    @SysLog("修改打印模板")
    public R<SysPrintTemplateVO> edit(@RequestPart("template") @Valid PrintTemplateDTO template,
                                      @RequestPart(value = "file", required = false) MultipartFile file) {
        return R.ok(toVO(service.save(template, file, false)));
    }

    @DeleteMapping("/{id}")
    @SaCheckPermission("system:print:template:edit")
    @SysLog("删除打印模板")
    public R<Void> remove(@PathVariable("id") Long id, @RequestParam("version") Integer version) {
        service.remove(id, version);
        return R.ok();
    }

    private SysPrintTemplateVO toVO(SysPrintTemplate entity) {
        if (entity == null) {
            return null;
        }
        SysPrintTemplateVO vo = new SysPrintTemplateVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
