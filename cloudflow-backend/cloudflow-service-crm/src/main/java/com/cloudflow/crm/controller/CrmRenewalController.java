package com.cloudflow.crm.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.crm.domain.CrmRenewal;
import com.cloudflow.crm.domain.dto.CrmRenewalQueryDTO;
import com.cloudflow.crm.domain.dto.CrmRenewalSaveDTO;
import com.cloudflow.crm.domain.vo.CrmRenewalVO;
import com.cloudflow.crm.service.ICrmCustomerService;
import com.cloudflow.crm.service.ICrmRenewalService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/renewal")
@SaCheckLogin
@RequiredArgsConstructor
public class CrmRenewalController {

    private final ICrmRenewalService crmRenewalService;
    private final ICrmCustomerService customerService;

    @GetMapping("/list")
    @SaCheckPermission("crm:renewal:list")
    public R<PageResult<CrmRenewalVO>> list(CrmRenewalQueryDTO query, PageQuery pageQuery) {
        return R.ok(crmRenewalService.queryPage(query == null ? new CrmRenewal() : query.toEntity(), pageQuery));
    }

    @GetMapping("/{id}")
    @SaCheckPermission("crm:renewal:list")
    public R<CrmRenewalVO> getInfo(@PathVariable("id") Long id) {
        try {
            return R.ok(crmRenewalService.getRenewalInfo(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("新增CRM续约")
    @RepeatSubmit
    @PostMapping
    @SaCheckPermission("crm:renewal:add")
    public R<Void> add(@RequestBody CrmRenewalSaveDTO renewal) {
        try {
            return R.result(crmRenewalService.createRenewal(renewal == null ? null : renewal.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改CRM续约")
    @PutMapping
    @SaCheckPermission("crm:renewal:edit")
    public R<Void> edit(@RequestBody CrmRenewalSaveDTO renewal) {
        try {
            return R.result(crmRenewalService.updateRenewal(renewal == null ? null : renewal.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("提交CRM续约审批")
    @RepeatSubmit
    @PostMapping("/submit/{id}")
    @SaCheckPermission("crm:renewal:submit")
    public R<Void> submit(@PathVariable("id") Long id) {
        try {
            return R.result(crmRenewalService.submitRenewal(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除CRM续约")
    @DeleteMapping("/{ids}")
    @SaCheckPermission("crm:renewal:remove")
    public R<Void> remove(@PathVariable("ids") List<Long> ids) {
        for (Long id : ids) {
            CrmRenewal persisted;
            try {
                persisted = crmRenewalService.getAccessibleRenewal(id);
            } catch (IllegalArgumentException e) {
                return R.fail(e.getMessage());
            }
            CrmRenewal renewal = new CrmRenewal();
            renewal.setRenewalId(id);
            renewal.setDeleted(1);
            crmRenewalService.updateById(renewal);
            customerService.refreshHealth(persisted.getCustomerId());
        }
        return R.ok();
    }
}
