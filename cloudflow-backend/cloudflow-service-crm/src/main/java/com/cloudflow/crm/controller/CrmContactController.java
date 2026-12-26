package com.cloudflow.crm.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.crm.domain.CrmContact;
import com.cloudflow.crm.domain.dto.CrmContactQueryDTO;
import com.cloudflow.crm.domain.dto.CrmContactSaveDTO;
import com.cloudflow.crm.domain.vo.CrmContactSensitiveVO;
import com.cloudflow.crm.domain.vo.CrmContactVO;
import com.cloudflow.crm.service.ICrmContactService;
import com.cloudflow.crm.service.impl.CrmSensitiveAccessService;
import com.cloudflow.crm.support.CrmControllerConverter;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/contact")
@SaCheckLogin
@RequiredArgsConstructor
public class CrmContactController {

    private final ICrmContactService crmContactService;
    private final CrmSensitiveAccessService crmSensitiveAccessService;

    @GetMapping("/list")
    @SaCheckPermission("crm:contact:list")
    public R<PageResult<CrmContactVO>> list(CrmContactQueryDTO query, PageQuery pageQuery) {
        return R.ok(CrmControllerConverter.mapPage(
                crmContactService.queryPage(CrmControllerConverter.toContactQueryEntity(query), pageQuery),
                CrmControllerConverter::toContactVO));
    }

    @GetMapping("/{id}")
    @SaCheckPermission("crm:contact:list")
    public R<CrmContactVO> getInfo(@PathVariable("id") Long id) {
        CrmContact contact = crmContactService.getById(id);
        return contact == null || !Integer.valueOf(0).equals(contact.getDeleted())
                ? R.fail("联系人不存在")
                : R.ok(CrmControllerConverter.toContactVO(contact));
    }

    @GetMapping("/{id}/sensitive")
    @SaCheckPermission("crm:contact:list")
    public R<CrmContactSensitiveVO> getSensitive(@PathVariable("id") Long id,
                                                 @RequestParam(value = "scene", defaultValue = "VIEW") String scene) {
        try {
            return R.ok(crmSensitiveAccessService.revealContactSensitive(id, scene));
        } catch (IllegalArgumentException e) {
            return R.fail(400, e.getMessage());
        }
    }

    @SysLog("新增CRM联系人")
    @RepeatSubmit
    @PostMapping
    @SaCheckPermission("crm:contact:add")
    public R<Void> add(@RequestBody CrmContactSaveDTO contact) {
        try {
            return R.result(crmContactService.createContact(CrmControllerConverter.toContactEntity(contact)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改CRM联系人")
    @PutMapping
    @SaCheckPermission("crm:contact:edit")
    public R<Void> edit(@RequestBody CrmContactSaveDTO contact) {
        try {
            return R.result(crmContactService.updateContact(CrmControllerConverter.toContactEntity(contact)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除CRM联系人")
    @DeleteMapping("/{ids}")
    @SaCheckPermission("crm:contact:remove")
    public R<Void> remove(@PathVariable("ids") List<Long> ids) {
        List<CrmContact> updates = new ArrayList<>();
        for (Long id : ids) {
            CrmContact contact = new CrmContact();
            contact.setContactId(id);
            contact.setDeleted(1);
            updates.add(contact);
        }
        crmContactService.updateBatchById(updates);
        return R.ok();
    }
}
