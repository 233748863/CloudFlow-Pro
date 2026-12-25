package com.cloudflow.hr.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.hr.domain.dto.talent.HrTalentCalibrationSessionDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentDevelopmentActionDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentDevelopmentActionQueryDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentDevelopmentCompleteDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentParticipantDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentPoolDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentPoolJoinDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentPoolQueryDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentReviewDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentReviewQueryDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentSuccessionPlanDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentSuccessionPlanQueryDTO;
import com.cloudflow.hr.domain.dto.talent.HrTalentSuccessorDTO;
import com.cloudflow.hr.domain.vo.talent.HrTalentArchiveVO;
import com.cloudflow.hr.domain.vo.talent.HrTalentCalibrationSessionVO;
import com.cloudflow.hr.domain.vo.talent.HrTalentDevelopmentActionVO;
import com.cloudflow.hr.domain.vo.talent.HrTalentNineGridVO;
import com.cloudflow.hr.domain.vo.talent.HrTalentParticipantVO;
import com.cloudflow.hr.domain.vo.talent.HrTalentPoolListVO;
import com.cloudflow.hr.domain.vo.talent.HrTalentPoolMemberVO;
import com.cloudflow.hr.domain.vo.talent.HrTalentReviewListVO;
import com.cloudflow.hr.domain.vo.talent.HrTalentReviewVO;
import com.cloudflow.hr.domain.vo.talent.HrTalentSuccessionPlanListVO;
import com.cloudflow.hr.domain.vo.talent.HrTalentSuccessionPlanVO;
import com.cloudflow.hr.service.IHrTalentArchiveService;
import com.cloudflow.hr.service.IHrTalentDevelopmentService;
import com.cloudflow.hr.service.IHrTalentPoolService;
import com.cloudflow.hr.service.IHrTalentReviewService;
import com.cloudflow.hr.service.IHrTalentSuccessionService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * HR 人才盘点、继任计划、人才池、培养行动与人才档案统一控制器。
 */
@RestController
@RequestMapping("/talent")
@RequiredArgsConstructor
public class HrTalentController {

    private final IHrTalentReviewService hrTalentReviewService;
    private final IHrTalentSuccessionService hrTalentSuccessionService;
    private final IHrTalentPoolService hrTalentPoolService;
    private final IHrTalentDevelopmentService hrTalentDevelopmentService;
    private final IHrTalentArchiveService hrTalentArchiveService;

    // ==================== 人才盘点与九宫格 ====================

    @GetMapping("/reviews")
    @SaCheckPermission("hr:talent:review:list")
    public R<PageResult<HrTalentReviewListVO>> pageReviews(@Validated @ModelAttribute HrTalentReviewQueryDTO query) {
        return R.ok(hrTalentReviewService.page(query));
    }

    @GetMapping("/reviews/{id}")
    @SaCheckPermission("hr:talent:review:list")
    public R<HrTalentReviewVO> getReview(@PathVariable Long id) {
        return R.ok(hrTalentReviewService.getReview(id));
    }

    @SysLog("新增人才盘点活动")
    @RepeatSubmit
    @PostMapping("/reviews")
    @SaCheckPermission("hr:talent:review:add")
    public R<Long> createReview(@Validated @RequestBody HrTalentReviewDTO dto) {
        return R.ok(hrTalentReviewService.createReview(dto));
    }

    @SysLog("修改人才盘点活动")
    @PutMapping("/reviews/{id}")
    @SaCheckPermission("hr:talent:review:edit")
    public R<Void> updateReview(@PathVariable Long id, @Validated @RequestBody HrTalentReviewDTO dto) {
        hrTalentReviewService.updateReview(id, dto);
        return R.ok();
    }

    @SysLog("拉取统一绩效快照")
    @RepeatSubmit
    @PostMapping("/reviews/{id}/snapshot-performance")
    @SaCheckPermission("hr:talent:review:snapshot")
    public R<Integer> snapshotPerformance(@PathVariable Long id, @RequestParam Long cycleId) {
        return R.ok(hrTalentReviewService.snapshotPerformance(id, cycleId));
    }

    @SysLog("校准盘点参与人")
    @PatchMapping("/reviews/{id}/participants/{employeeId}")
    @SaCheckPermission("hr:talent:review:calibrate")
    public R<Void> upsertParticipant(@PathVariable Long id,
                                     @PathVariable Long employeeId,
                                     @Validated @RequestBody HrTalentParticipantDTO dto) {
        hrTalentReviewService.upsertParticipant(id, employeeId, dto);
        return R.ok();
    }

    @SysLog("九宫格拖拽落格")
    @PatchMapping("/reviews/{id}/participants/{employeeId}/grid-cell")
    @SaCheckPermission("hr:talent:review:calibrate")
    public R<Void> moveGridCell(@PathVariable Long id,
                                @PathVariable Long employeeId,
                                @RequestParam Integer gridCell) {
        hrTalentReviewService.moveGridCell(id, employeeId, gridCell);
        return R.ok();
    }

    @GetMapping("/reviews/{id}/grid")
    @SaCheckPermission("hr:talent:review:list")
    public R<HrTalentNineGridVO> grid(@PathVariable Long id) {
        Map<Integer, List<HrTalentParticipantVO>> cells = hrTalentReviewService.loadNineBox(id);
        HrTalentNineGridVO vo = new HrTalentNineGridVO();
        vo.setCells(cells);
        return R.ok(vo);
    }

    @SysLog("发起人才盘点发布")
    @RepeatSubmit
    @PostMapping("/reviews/{id}/publish")
    @SaCheckPermission("hr:talent:review:publish")
    public R<String> publishReview(@PathVariable Long id) {
        return R.ok(hrTalentReviewService.publish(id));
    }

    @SysLog("创建校准会议")
    @RepeatSubmit
    @PostMapping("/reviews/{id}/calibration-sessions")
    @SaCheckPermission("hr:talent:review:session")
    public R<Long> createCalibration(@PathVariable Long id,
                                     @Validated @RequestBody HrTalentCalibrationSessionDTO dto) {
        return R.ok(hrTalentReviewService.createCalibrationSession(id, dto));
    }

    @GetMapping("/reviews/{id}/calibration-sessions")
    @SaCheckPermission("hr:talent:review:session")
    public R<PageResult<HrTalentCalibrationSessionVO>> listCalibrations(@PathVariable Long id) {
        return R.ok(hrTalentReviewService.listCalibrationSessions(id));
    }

    @SysLog("修改校准会议")
    @PutMapping("/calibration-sessions/{sessionId}")
    @SaCheckPermission("hr:talent:review:session")
    public R<Void> updateCalibration(@PathVariable Long sessionId,
                                     @Validated @RequestBody HrTalentCalibrationSessionDTO dto) {
        hrTalentReviewService.updateCalibrationSession(sessionId, dto);
        return R.ok();
    }

    // ==================== 继任计划 ====================

    @GetMapping("/succession-plans")
    @SaCheckPermission("hr:talent:succession:list")
    public R<PageResult<HrTalentSuccessionPlanListVO>> pageSuccessionPlans(
            @Validated @ModelAttribute HrTalentSuccessionPlanQueryDTO query) {
        return R.ok(hrTalentSuccessionService.pagePlans(query));
    }

    @GetMapping("/succession-plans/{id}")
    @SaCheckPermission("hr:talent:succession:list")
    public R<HrTalentSuccessionPlanVO> getSuccessionPlan(@PathVariable Long id) {
        return R.ok(hrTalentSuccessionService.getPlan(id));
    }

    @SysLog("新增继任计划")
    @RepeatSubmit
    @PostMapping("/succession-plans")
    @SaCheckPermission("hr:talent:succession:add")
    public R<Long> createSuccessionPlan(@Validated @RequestBody HrTalentSuccessionPlanDTO dto) {
        return R.ok(hrTalentSuccessionService.createPlan(dto));
    }

    @SysLog("修改继任计划")
    @PutMapping("/succession-plans/{id}")
    @SaCheckPermission("hr:talent:succession:edit")
    public R<Void> updateSuccessionPlan(@PathVariable Long id, @Validated @RequestBody HrTalentSuccessionPlanDTO dto) {
        hrTalentSuccessionService.updatePlan(id, dto);
        return R.ok();
    }

    @SysLog("删除继任计划")
    @DeleteMapping("/succession-plans/{id}")
    @SaCheckPermission("hr:talent:succession:remove")
    public R<Void> deleteSuccessionPlan(@PathVariable Long id) {
        hrTalentSuccessionService.deletePlan(id);
        return R.ok();
    }

    @SysLog("提名继任人")
    @RepeatSubmit
    @PostMapping("/succession-plans/{id}/successors")
    @SaCheckPermission("hr:talent:succession:nominate")
    public R<Long> addSuccessor(@PathVariable Long id, @Validated @RequestBody HrTalentSuccessorDTO dto) {
        return R.ok(hrTalentSuccessionService.addSuccessor(id, dto));
    }

    @SysLog("移除继任人")
    @DeleteMapping("/succession-plans/successors/{successorId}")
    @SaCheckPermission("hr:talent:succession:nominate")
    public R<Void> removeSuccessor(@PathVariable Long successorId) {
        hrTalentSuccessionService.removeSuccessor(successorId);
        return R.ok();
    }

    @SysLog("发起继任计划发布")
    @RepeatSubmit
    @PostMapping("/succession-plans/{id}/publish")
    @SaCheckPermission("hr:talent:succession:publish")
    public R<String> publishSuccessionPlan(@PathVariable Long id) {
        return R.ok(hrTalentSuccessionService.publish(id));
    }

    // ==================== 人才池 ====================

    @GetMapping("/pools")
    @SaCheckPermission("hr:talent:pool:list")
    public R<PageResult<HrTalentPoolListVO>> pagePools(@Validated @ModelAttribute HrTalentPoolQueryDTO query) {
        return R.ok(hrTalentPoolService.pagePools(query));
    }

    @SysLog("新增人才池")
    @RepeatSubmit
    @PostMapping("/pools")
    @SaCheckPermission("hr:talent:pool:add")
    public R<Long> createPool(@Validated @RequestBody HrTalentPoolDTO dto) {
        return R.ok(hrTalentPoolService.createPool(dto));
    }

    @SysLog("修改人才池")
    @PutMapping("/pools/{id}")
    @SaCheckPermission("hr:talent:pool:edit")
    public R<Void> updatePool(@PathVariable Long id, @Validated @RequestBody HrTalentPoolDTO dto) {
        hrTalentPoolService.updatePool(id, dto);
        return R.ok();
    }

    @SysLog("删除人才池")
    @DeleteMapping("/pools/{id}")
    @SaCheckPermission("hr:talent:pool:remove")
    public R<Void> deletePool(@PathVariable Long id) {
        hrTalentPoolService.deletePool(id);
        return R.ok();
    }

    @GetMapping("/pools/{id}/members")
    @SaCheckPermission("hr:talent:pool:list")
    public R<List<HrTalentPoolMemberVO>> listPoolMembers(@PathVariable Long id) {
        return R.ok(hrTalentPoolService.listMembers(id));
    }

    @SysLog("加入人才池")
    @RepeatSubmit
    @PostMapping("/pools/{id}/members")
    @SaCheckPermission("hr:talent:pool:join")
    public R<Void> joinPool(@PathVariable Long id, @Validated @RequestBody HrTalentPoolJoinDTO dto) {
        hrTalentPoolService.joinPool(id, dto.getEmployeeId(), dto.getSourceReviewId());
        return R.ok();
    }

    @SysLog("退出人才池")
    @DeleteMapping("/pools/{id}/members/{employeeId}")
    @SaCheckPermission("hr:talent:pool:exit")
    public R<Void> exitPool(@PathVariable Long id,
                            @PathVariable Long employeeId,
                            @RequestParam(required = false) String reason) {
        hrTalentPoolService.exitPool(id, employeeId, reason);
        return R.ok();
    }

    // ==================== 培养行动 ====================

    @GetMapping("/development")
    @SaCheckPermission("hr:talent:dev:list")
    public R<PageResult<HrTalentDevelopmentActionVO>> pageDevelopmentActions(
            @Validated @ModelAttribute HrTalentDevelopmentActionQueryDTO query) {
        return R.ok(hrTalentDevelopmentService.pageActions(query));
    }

    @SysLog("新增培养行动")
    @RepeatSubmit
    @PostMapping("/development")
    @SaCheckPermission("hr:talent:dev:add")
    public R<Long> createDevelopmentAction(@Validated @RequestBody HrTalentDevelopmentActionDTO dto) {
        return R.ok(hrTalentDevelopmentService.createAction(dto));
    }

    @SysLog("修改培养行动")
    @PutMapping("/development/{id}")
    @SaCheckPermission("hr:talent:dev:edit")
    public R<Void> updateDevelopmentAction(@PathVariable Long id,
                                           @Validated @RequestBody HrTalentDevelopmentActionDTO dto) {
        hrTalentDevelopmentService.updateAction(id, dto);
        return R.ok();
    }

    @SysLog("删除培养行动")
    @DeleteMapping("/development/{id}")
    @SaCheckPermission("hr:talent:dev:remove")
    public R<Void> deleteDevelopmentAction(@PathVariable Long id) {
        hrTalentDevelopmentService.deleteAction(id);
        return R.ok();
    }

    @SysLog("完成培养行动")
    @RepeatSubmit
    @PostMapping("/development/{id}/complete")
    @SaCheckPermission("hr:talent:dev:complete")
    public R<Void> completeDevelopmentAction(@PathVariable Long id,
                                             @Validated @RequestBody HrTalentDevelopmentCompleteDTO dto) {
        hrTalentDevelopmentService.completeAction(id, dto.getEvaluationScore(), dto.getEvaluationNotes());
        return R.ok();
    }

    // ==================== 人才档案 ====================

    @GetMapping("/archive/mine")
    @SaCheckPermission("hr:talent:archive:mine")
    public R<HrTalentArchiveVO> myArchive() {
        return R.ok(hrTalentArchiveService.getMyArchive());
    }

    @GetMapping("/archive/employees/{employeeId}")
    @SaCheckPermission("hr:talent:archive:view")
    public R<HrTalentArchiveVO> employeeArchive(@PathVariable Long employeeId) {
        return R.ok(hrTalentArchiveService.getArchive(employeeId));
    }
}
