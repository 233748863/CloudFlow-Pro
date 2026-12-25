package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.hr.client.vo.DeptTreeVO;
import com.cloudflow.hr.domain.dto.HrHeadcountPayload;
import com.cloudflow.hr.domain.dto.HrJobLevelPayload;
import com.cloudflow.hr.domain.dto.HrPositionFamilyPayload;
import com.cloudflow.hr.domain.dto.HrPositionPayload;
import com.cloudflow.hr.domain.dto.organization.HrOrganizationCommonQueryDTO;
import com.cloudflow.hr.domain.vo.organization.HrHeadcountStatisticsVO;
import com.cloudflow.hr.domain.vo.organization.HrHeadcountVO;
import com.cloudflow.hr.domain.vo.organization.HrJobLevelVO;
import com.cloudflow.hr.domain.vo.organization.HrPositionFamilyVO;
import com.cloudflow.hr.domain.vo.organization.HrPositionVO;
import com.cloudflow.hr.service.HrOrgDirectoryService;
import com.cloudflow.hr.service.HrOrganizationService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * HR 组织体系统一控制器（部门树、职族、职级、岗位、编制）。
 */
@RestController
@RequestMapping("/organization")
@RequiredArgsConstructor
public class HrOrganizationController {

    private final HrOrganizationService organizationService;
    private final HrOrgDirectoryService orgDirectoryService;

    @GetMapping("/dept-tree")
    @SaCheckPermission("hr:organization:list")
    public R<List<DeptTreeVO>> deptTree() {
        return R.ok(orgDirectoryService.getDeptTree(null));
    }

    @GetMapping("/families")
    @SaCheckPermission("hr:organization:list")
    public R<List<HrPositionFamilyVO>> listFamilies(@Validated @ModelAttribute HrOrganizationCommonQueryDTO query) {
        return R.ok(organizationService.listFamilies(query));
    }

    @SysLog("新增HR职族")
    @RepeatSubmit
    @PostMapping("/families")
    @SaCheckPermission("hr:organization:add")
    public R<Long> createFamily(@RequestBody HrPositionFamilyPayload payload) {
        return R.ok(organizationService.createFamily(payload));
    }

    @SysLog("修改HR职族")
    @PutMapping("/families/{id}")
    @SaCheckPermission("hr:organization:edit")
    public R<Void> updateFamily(@PathVariable Long id, @RequestBody HrPositionFamilyPayload payload) {
        organizationService.updateFamily(id, payload);
        return R.ok();
    }

    @SysLog("删除HR职族")
    @DeleteMapping("/families/{id}")
    @SaCheckPermission("hr:organization:remove")
    public R<Void> deleteFamily(@PathVariable Long id) {
        organizationService.deleteFamily(id);
        return R.ok();
    }

    @GetMapping("/levels")
    @SaCheckPermission("hr:organization:list")
    public R<List<HrJobLevelVO>> listLevels(@Validated @ModelAttribute HrOrganizationCommonQueryDTO query) {
        return R.ok(organizationService.listLevels(query));
    }

    @SysLog("新增HR职级")
    @RepeatSubmit
    @PostMapping("/levels")
    @SaCheckPermission("hr:organization:add")
    public R<Long> createLevel(@RequestBody HrJobLevelPayload payload) {
        return R.ok(organizationService.createLevel(payload));
    }

    @SysLog("修改HR职级")
    @PutMapping("/levels/{id}")
    @SaCheckPermission("hr:organization:edit")
    public R<Void> updateLevel(@PathVariable Long id, @RequestBody HrJobLevelPayload payload) {
        organizationService.updateLevel(id, payload);
        return R.ok();
    }

    @SysLog("删除HR职级")
    @DeleteMapping("/levels/{id}")
    @SaCheckPermission("hr:organization:remove")
    public R<Void> deleteLevel(@PathVariable Long id) {
        organizationService.deleteLevel(id);
        return R.ok();
    }

    @GetMapping("/positions")
    @SaCheckPermission("hr:organization:list")
    public R<List<HrPositionVO>> listPositions(@Validated @ModelAttribute HrOrganizationCommonQueryDTO query) {
        return R.ok(organizationService.listPositions(query));
    }

    @SysLog("新增HR岗位")
    @RepeatSubmit
    @PostMapping("/positions")
    @SaCheckPermission("hr:organization:add")
    public R<Long> createPosition(@RequestBody HrPositionPayload payload) {
        return R.ok(organizationService.createPosition(payload));
    }

    @SysLog("修改HR岗位")
    @PutMapping("/positions/{id}")
    @SaCheckPermission("hr:organization:edit")
    public R<Void> updatePosition(@PathVariable Long id, @RequestBody HrPositionPayload payload) {
        organizationService.updatePosition(id, payload);
        return R.ok();
    }

    @SysLog("删除HR岗位")
    @DeleteMapping("/positions/{id}")
    @SaCheckPermission("hr:organization:remove")
    public R<Void> deletePosition(@PathVariable Long id) {
        organizationService.deletePosition(id);
        return R.ok();
    }

    @GetMapping("/headcounts")
    @SaCheckPermission("hr:organization:list")
    public R<List<HrHeadcountVO>> listHeadcounts(@Validated @ModelAttribute HrOrganizationCommonQueryDTO query) {
        return R.ok(organizationService.listHeadcounts(query));
    }

    @SysLog("新增HR编制")
    @RepeatSubmit
    @PostMapping("/headcounts")
    @SaCheckPermission("hr:organization:add")
    public R<Long> createHeadcount(@RequestBody HrHeadcountPayload payload) {
        return R.ok(organizationService.createHeadcount(payload));
    }

    @SysLog("修改HR编制")
    @PutMapping("/headcounts/{id}")
    @SaCheckPermission("hr:organization:edit")
    public R<Void> updateHeadcount(@PathVariable Long id, @RequestBody HrHeadcountPayload payload) {
        organizationService.updateHeadcount(id, payload);
        return R.ok();
    }

    @SysLog("更新HR编制实配人数")
    @PutMapping("/headcounts/{id}/actual-count")
    @SaCheckPermission("hr:organization:edit")
    public R<Void> updateActualCount(@PathVariable Long id, @RequestParam Integer actualCount) {
        organizationService.setHeadcountActualCount(id, actualCount);
        return R.ok();
    }

    @GetMapping("/headcounts/{id}/statistics")
    @SaCheckPermission("hr:organization:view")
    public R<HrHeadcountStatisticsVO> getHeadcountStatistics(@PathVariable Long id) {
        return R.ok(organizationService.getHeadcountStatistics(id));
    }
}
