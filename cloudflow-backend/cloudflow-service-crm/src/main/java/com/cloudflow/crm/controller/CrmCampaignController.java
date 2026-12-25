package com.cloudflow.crm.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.message.api.MessageEmailTemplateChoice;
import com.cloudflow.crm.domain.dto.CrmAudienceCondition;
import com.cloudflow.crm.domain.dto.CrmCampaignQueryDTO;
import com.cloudflow.crm.domain.dto.CrmCampaignSaveDTO;
import com.cloudflow.crm.domain.dto.CrmMassEmailCommand;
import com.cloudflow.crm.domain.dto.CrmMassEmailDraft;
import com.cloudflow.crm.domain.dto.CrmTargetListSaveDTO;
import com.cloudflow.crm.domain.vo.CrmCampaignAudienceVO;
import com.cloudflow.crm.domain.vo.CrmCampaignDetailVO;
import com.cloudflow.crm.domain.vo.CrmCampaignVO;
import com.cloudflow.crm.domain.vo.CrmMassEmailDetailVO;
import com.cloudflow.crm.domain.vo.CrmMassEmailPreviewVO;
import com.cloudflow.crm.domain.vo.CrmMassEmailRecipientVO;
import com.cloudflow.crm.domain.vo.CrmMassEmailVO;
import com.cloudflow.crm.domain.vo.CrmTargetListDetailVO;
import com.cloudflow.crm.domain.vo.CrmTargetListMemberVO;
import com.cloudflow.crm.domain.vo.CrmTargetListVO;
import com.cloudflow.crm.service.impl.CrmAudienceService;
import com.cloudflow.crm.service.impl.CrmCampaignDeliveryService;
import com.cloudflow.crm.service.impl.CrmCampaignService;
import com.cloudflow.crm.service.impl.CrmTargetListService;
import com.cloudflow.crm.support.CrmControllerConverter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * CRM 营销活动、目标名单与群发邮件控制器（合并原 CrmTargetListController、CrmMassEmailController）。
 */
@RestController
@RequiredArgsConstructor
public class CrmCampaignController {

    private final CrmCampaignService campaignService;
    private final CrmCampaignDeliveryService deliveryService;
    private final CrmTargetListService targetListService;
    private final CrmAudienceService audienceService;

    @GetMapping("/campaign/list")
    @SaCheckPermission("crm:campaign:list")
    public R<PageResult<CrmCampaignVO>> list(CrmCampaignQueryDTO query, PageQuery page) {
        return R.ok(CrmControllerConverter.mapPage(
                campaignService.page(CrmControllerConverter.toCampaignQueryEntity(query), page),
                CrmControllerConverter::toCampaignVO));
    }

    @GetMapping("/campaign/{id}")
    @SaCheckPermission("crm:campaign:list")
    public R<CrmCampaignDetailVO> detail(@PathVariable("id") Long id) {
        return R.ok(CrmControllerConverter.toCampaignDetailVO(campaignService.detail(id)));
    }

    @SysLog("保存营销活动")
    @PostMapping("/campaign")
    @RepeatSubmit
    @SaCheckPermission("crm:campaign:edit")
    public R<CrmCampaignVO> save(@RequestBody CrmCampaignSaveDTO request) {
        return R.ok(CrmControllerConverter.toCampaignVO(
                campaignService.save(CrmControllerConverter.toCampaignRequest(request))));
    }

    @SysLog("修改营销活动")
    @PutMapping("/campaign")
    @SaCheckPermission("crm:campaign:edit")
    public R<CrmCampaignVO> update(@RequestBody CrmCampaignSaveDTO request) {
        return R.ok(CrmControllerConverter.toCampaignVO(
                campaignService.save(CrmControllerConverter.toCampaignRequest(request))));
    }

    @GetMapping("/campaign/{id}/audience")
    @SaCheckPermission("crm:campaign:list")
    public R<CrmCampaignAudienceVO> audience(@PathVariable("id") Long id) {
        return R.ok(CrmControllerConverter.toCampaignAudienceVO(campaignService.recipients(id)));
    }

    @SysLog("重算营销收入归因")
    @PostMapping("/campaign/{id}/recalculate")
    @RepeatSubmit
    @SaCheckPermission("crm:campaign:recalculate")
    public R<CrmCampaignVO> recalculate(@PathVariable("id") Long id) {
        return R.ok(CrmControllerConverter.toCampaignVO(campaignService.recalculate(id)));
    }

    @SysLog(value = "请求营销邮件发送", logParams = false)
    @PostMapping("/campaign/{id}/send")
    @RepeatSubmit
    @SaCheckPermission("crm:campaign:send")
    public R<CrmMassEmailVO> send(@PathVariable("id") Long id,
                                  @RequestParam("massEmailId") Long massEmailId,
                                  @RequestBody CrmMassEmailCommand command) {
        campaignService.assertWritable(campaignService.accessible(id));
        if (deliveryService.list(id).stream().noneMatch(task -> massEmailId.equals(task.getMassEmailId()))) {
            return R.fail("邮件任务与活动不一致");
        }
        return R.ok(CrmControllerConverter.toMassEmailVO(deliveryService.send(massEmailId, command)));
    }

    @SysLog("删除营销活动")
    @DeleteMapping("/campaign/{id}")
    @SaCheckPermission("crm:campaign:remove")
    public R<Void> delete(@PathVariable("id") Long id) {
        campaignService.delete(id);
        return R.ok();
    }

    @GetMapping("/target-list/list")
    @SaCheckPermission("crm:target-list:list")
    public R<List<CrmTargetListVO>> listTargetLists() {
        return R.ok(CrmControllerConverter.mapList(
                targetListService.list(),
                CrmControllerConverter::toTargetListVO));
    }

    @GetMapping("/target-list/{id}")
    @SaCheckPermission("crm:target-list:list")
    public R<CrmTargetListDetailVO> targetListDetail(@PathVariable("id") Long id) {
        return R.ok(CrmControllerConverter.toTargetListDetailVO(targetListService.detail(id)));
    }

    @SysLog("保存营销目标名单")
    @PostMapping("/target-list")
    @RepeatSubmit
    @SaCheckPermission("crm:target-list:edit")
    public R<CrmTargetListVO> saveTargetList(@RequestBody CrmTargetListSaveDTO request) {
        return R.ok(CrmControllerConverter.toTargetListVO(
                targetListService.save(CrmControllerConverter.toTargetListRequest(request))));
    }

    @SysLog("预览营销名单条件")
    @PostMapping("/target-list/preview")
    @RepeatSubmit.Disabled
    @SaCheckPermission("crm:target-list:edit")
    public R<List<CrmTargetListMemberVO>> previewTargetList(@RequestBody CrmAudienceCondition condition) {
        return R.ok(audienceService.query(condition).stream()
                .map(CrmAudienceService::masked)
                .map(CrmControllerConverter::toTargetListMemberVO)
                .toList());
    }

    @SysLog("刷新营销名单")
    @PostMapping("/target-list/{id}/refresh")
    @RepeatSubmit
    @SaCheckPermission("crm:target-list:edit")
    public R<CrmTargetListVO> refreshTargetList(@PathVariable("id") Long id) {
        return R.ok(CrmControllerConverter.toTargetListVO(targetListService.refresh(id)));
    }

    @SysLog("删除营销名单")
    @DeleteMapping("/target-list/{id}")
    @SaCheckPermission("crm:target-list:remove")
    public R<Void> deleteTargetList(@PathVariable("id") Long id) {
        targetListService.delete(id);
        return R.ok();
    }

    @GetMapping("/target-list/{id}/export")
    @SaCheckPermission("crm:target-list:export")
    public ResponseEntity<byte[]> exportTargetList(@PathVariable("id") Long id) {
        return ResponseEntity.ok()
                .header("Content-Type", "text/csv;charset=UTF-8")
                .header("Content-Disposition", "attachment; filename=crm-target-list-" + id + ".csv")
                .body(targetListService.export(id));
    }

    @GetMapping("/campaign/mass-email/templates")
    @SaCheckPermission("crm:campaign:send")
    public R<List<MessageEmailTemplateChoice>> massEmailTemplates() {
        return R.ok(deliveryService.templates());
    }

    @GetMapping("/campaign/mass-email/list")
    @SaCheckPermission("crm:campaign:list")
    public R<List<CrmMassEmailVO>> listMassEmails(@RequestParam("campaignId") Long campaignId) {
        return R.ok(CrmControllerConverter.mapList(
                deliveryService.list(campaignId),
                CrmControllerConverter::toMassEmailVO));
    }

    @GetMapping("/campaign/mass-email/{id}")
    @SaCheckPermission("crm:campaign:list")
    public R<CrmMassEmailDetailVO> massEmailDetail(@PathVariable("id") Long id, PageQuery page) {
        return R.ok(CrmControllerConverter.toMassEmailDetailVO(deliveryService.detail(id, page)));
    }

    @PostMapping("/campaign/mass-email")
    @SaCheckPermission("crm:campaign:send")
    @RepeatSubmit
    @SysLog(value = "保存营销邮件草稿", logParams = false)
    public R<CrmMassEmailVO> saveMassEmail(@RequestBody CrmMassEmailDraft request) {
        return R.ok(CrmControllerConverter.toMassEmailVO(deliveryService.save(request)));
    }

    @PostMapping("/campaign/mass-email/{id}/preview")
    @SaCheckPermission("crm:campaign:send")
    @RepeatSubmit.Disabled
    @SysLog(value = "预览营销邮件发送对象", logParams = false)
    public R<CrmMassEmailPreviewVO> previewMassEmail(@PathVariable("id") Long id) {
        return R.ok(CrmControllerConverter.toMassEmailPreviewVO(deliveryService.preview(id)));
    }

    @PostMapping("/campaign/mass-email/{id}/send")
    @SaCheckPermission("crm:campaign:send")
    @RepeatSubmit
    @SysLog(value = "提交营销邮件发送", logParams = false)
    public R<CrmMassEmailVO> sendMassEmail(@PathVariable("id") Long id, @RequestBody CrmMassEmailCommand command) {
        return R.ok(CrmControllerConverter.toMassEmailVO(deliveryService.send(id, command)));
    }

    @PostMapping("/campaign/mass-email/{id}/schedule")
    @SaCheckPermission("crm:campaign:send")
    @RepeatSubmit
    @SysLog(value = "安排营销邮件发送时间", logParams = false)
    public R<CrmMassEmailVO> scheduleMassEmail(@PathVariable("id") Long id, @RequestBody CrmMassEmailCommand command) {
        return R.ok(CrmControllerConverter.toMassEmailVO(deliveryService.schedule(id, command)));
    }

    @PostMapping("/campaign/mass-email/{id}/test")
    @SaCheckPermission("crm:campaign:send")
    @RepeatSubmit
    @SysLog(value = "发送指定邮箱测试邮件", logParams = false)
    public R<CrmMassEmailRecipientVO> testMassEmail(@PathVariable("id") Long id, @RequestBody CrmMassEmailCommand command) {
        return R.ok(CrmControllerConverter.toMassEmailRecipientVO(deliveryService.test(id, command)));
    }

    @PostMapping("/campaign/mass-email/{id}/cancel")
    @SaCheckPermission("crm:campaign:send")
    @RepeatSubmit
    @SysLog(value = "取消未发出的营销邮件", logParams = false)
    public R<CrmMassEmailVO> cancelMassEmail(@PathVariable("id") Long id, @RequestBody CrmMassEmailCommand command) {
        return R.ok(CrmControllerConverter.toMassEmailVO(deliveryService.cancel(id, command)));
    }
}
