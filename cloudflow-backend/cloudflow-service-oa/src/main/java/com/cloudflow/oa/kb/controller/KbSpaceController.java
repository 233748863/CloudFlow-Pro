package com.cloudflow.oa.kb.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.oa.kb.dto.KbMandatoryRemindDTO;
import com.cloudflow.oa.kb.dto.KbPageCommentCreateDTO;
import com.cloudflow.oa.kb.dto.KbPageCreateDTO;
import com.cloudflow.oa.kb.dto.KbPageMoveDTO;
import com.cloudflow.oa.kb.dto.KbPagePermissionConfigDTO;
import com.cloudflow.oa.kb.dto.KbPagePublishDTO;
import com.cloudflow.oa.kb.dto.KbPageUpdateDTO;
import com.cloudflow.oa.kb.dto.KbSpaceMemberConfigDTO;
import com.cloudflow.oa.kb.dto.KbSpaceSaveDTO;
import com.cloudflow.oa.kb.service.KbSpaceService;
import com.cloudflow.oa.kb.vo.KbEditLockVO;
import com.cloudflow.oa.kb.vo.KbMandatoryStatsVO;
import com.cloudflow.oa.kb.vo.KbMandatoryTodoVO;
import com.cloudflow.oa.kb.vo.KbPageCommentVO;
import com.cloudflow.oa.kb.vo.KbPageDetailVO;
import com.cloudflow.oa.kb.vo.KbPagePermissionDetailVO;
import com.cloudflow.oa.kb.vo.KbPageSearchItemVO;
import com.cloudflow.oa.kb.vo.KbPermissionEntryVO;
import com.cloudflow.oa.kb.vo.KbReadReceiptVO;
import com.cloudflow.oa.kb.vo.KbRemindResultVO;
import com.cloudflow.oa.kb.vo.KbSpaceVO;
import com.cloudflow.oa.kb.vo.KbSpaceWorkspaceVO;
import jakarta.validation.Valid;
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

import java.util.List;

/**
 * 现代协作知识空间控制器（空间管理、无限层级文档树、双向链接、划词批注、编辑软锁与必读签收）。
 */
@RestController
@RequestMapping("/kb")
@RequiredArgsConstructor
public class KbSpaceController {

    private final KbSpaceService kbSpaceService;

    // ==================== 知识空间与成员权限 ====================

    @GetMapping("/spaces")
    @SaCheckPermission("oa:kb-page:read")
    public R<List<KbSpaceVO>> listSpaces() {
        return R.ok(kbSpaceService.listAccessibleSpaces());
    }

    @SysLog("新建知识空间")
    @RepeatSubmit
    @PostMapping("/spaces")
    @SaCheckPermission("oa:kb-space:manage")
    public R<KbSpaceVO> createSpace(@Valid @RequestBody KbSpaceSaveDTO request) {
        return R.ok(kbSpaceService.createSpace(request));
    }

    @SysLog("更新知识空间")
    @PutMapping("/spaces/{spaceId}")
    @SaCheckPermission("oa:kb-space:manage")
    public R<KbSpaceVO> updateSpace(@PathVariable("spaceId") Long spaceId,
                                    @Valid @RequestBody KbSpaceSaveDTO request) {
        return R.ok(kbSpaceService.updateSpace(spaceId, request));
    }

    @SysLog("删除知识空间")
    @DeleteMapping("/spaces/{spaceId}")
    @SaCheckPermission("oa:kb-space:manage")
    public R<Void> deleteSpace(@PathVariable("spaceId") Long spaceId) {
        kbSpaceService.deleteSpace(spaceId);
        return R.ok();
    }

    @GetMapping("/spaces/{spaceId}/workspace")
    @SaCheckPermission("oa:kb-page:read")
    public R<KbSpaceWorkspaceVO> getWorkspace(@PathVariable("spaceId") Long spaceId) {
        return R.ok(kbSpaceService.getWorkspace(spaceId));
    }

    @GetMapping("/spaces/{spaceId}/members")
    @SaCheckPermission("oa:kb-page:read")
    public R<List<KbPermissionEntryVO>> listSpaceMembers(@PathVariable("spaceId") Long spaceId) {
        return R.ok(kbSpaceService.listSpaceMembers(spaceId));
    }

    @SysLog("配置知识空间成员权限")
    @PutMapping("/spaces/{spaceId}/members")
    @SaCheckPermission("oa:kb-space:manage")
    public R<List<KbPermissionEntryVO>> saveSpaceMembers(@PathVariable("spaceId") Long spaceId,
                                                         @Valid @RequestBody KbSpaceMemberConfigDTO request) {
        return R.ok(kbSpaceService.saveSpaceMembers(spaceId, request));
    }

    // ==================== 文档检索、老文档映射与文档树 CRUD ====================

    @GetMapping("/pages/search")
    @SaCheckPermission("oa:kb-page:read")
    public R<List<KbPageSearchItemVO>> searchPages(@RequestParam(value = "spaceId", required = false) Long spaceId,
                                                   @RequestParam(value = "keyword", required = false) String keyword,
                                                   @RequestParam(value = "limit", defaultValue = "20") Integer limit) {
        return R.ok(kbSpaceService.searchPages(spaceId, keyword, limit));
    }

    @GetMapping("/pages/legacy/{legacyDocId}")
    @SaCheckPermission("oa:kb-page:read")
    public R<KbPageDetailVO> getByLegacyDocId(@PathVariable("legacyDocId") Long legacyDocId) {
        return R.ok(kbSpaceService.getPageByLegacyDocId(legacyDocId));
    }

    @GetMapping("/pages/mandatory/my-todos")
    @SaCheckPermission("oa:kb-page:read")
    public R<List<KbMandatoryTodoVO>> listMyMandatoryTodos(@RequestParam(value = "spaceId", required = false) Long spaceId) {
        return R.ok(kbSpaceService.listMyMandatoryTodos(spaceId));
    }

    @SysLog("新建知识空间文档")
    @RepeatSubmit
    @PostMapping("/pages")
    @SaCheckPermission("oa:kb-page:write")
    public R<KbPageDetailVO> createPage(@Valid @RequestBody KbPageCreateDTO request) {
        return R.ok(kbSpaceService.createPage(request));
    }

    @GetMapping("/pages/{pageId}/detail")
    @SaCheckPermission("oa:kb-page:read")
    public R<KbPageDetailVO> getPageDetail(@PathVariable("pageId") Long pageId) {
        return R.ok(kbSpaceService.getPageDetail(pageId));
    }

    @SysLog("保存知识空间文档")
    @PutMapping("/pages/{pageId}")
    @SaCheckPermission("oa:kb-page:write")
    public R<KbPageDetailVO> updatePage(@PathVariable("pageId") Long pageId,
                                        @Valid @RequestBody KbPageUpdateDTO request) {
        return R.ok(kbSpaceService.updatePage(pageId, request));
    }

    @SysLog("发布知识空间文档")
    @RepeatSubmit
    @PostMapping("/pages/{pageId}/publish")
    @SaCheckPermission("oa:kb-page:write")
    public R<KbPageDetailVO> publishPage(@PathVariable("pageId") Long pageId,
                                         @RequestBody(required = false) KbPagePublishDTO request) {
        return R.ok(kbSpaceService.publishPage(pageId, request));
    }

    @SysLog("移动知识空间文档")
    @RepeatSubmit
    @PostMapping("/pages/{pageId}/move")
    @SaCheckPermission("oa:kb-page:write")
    public R<KbPageDetailVO> movePage(@PathVariable("pageId") Long pageId,
                                      @Valid @RequestBody KbPageMoveDTO request) {
        return R.ok(kbSpaceService.movePage(pageId, request));
    }

    @SysLog("删除知识空间文档")
    @DeleteMapping("/pages/{pageId}")
    @SaCheckPermission("oa:kb-page:write")
    public R<Void> deletePage(@PathVariable("pageId") Long pageId) {
        kbSpaceService.deletePage(pageId);
        return R.ok();
    }

    // ==================== 页面级权限覆写 ====================

    @GetMapping("/pages/{pageId}/permissions")
    @SaCheckPermission("oa:kb-page:read")
    public R<KbPagePermissionDetailVO> getPagePermissions(@PathVariable("pageId") Long pageId) {
        return R.ok(kbSpaceService.getPagePermissions(pageId));
    }

    @SysLog("配置知识文档页面权限")
    @PutMapping("/pages/{pageId}/permissions")
    @SaCheckPermission(value = {"oa:kb-space:manage", "oa:kb-page:write"}, mode = SaMode.OR)
    public R<KbPagePermissionDetailVO> savePagePermissions(@PathVariable("pageId") Long pageId,
                                                           @Valid @RequestBody KbPagePermissionConfigDTO request) {
        return R.ok(kbSpaceService.savePagePermissions(pageId, request));
    }

    // ==================== 编辑软锁 ====================

    @SysLog("申请或续期知识文档编辑软锁")
    @RepeatSubmit.Disabled
    @PostMapping("/pages/{pageId}/lock/acquire")
    @SaCheckPermission("oa:kb-page:write")
    public R<KbEditLockVO> acquireEditLock(@PathVariable("pageId") Long pageId) {
        return R.ok(kbSpaceService.acquireEditLock(pageId));
    }

    @SysLog("释放知识文档编辑软锁")
    @RepeatSubmit.Disabled
    @PostMapping("/pages/{pageId}/lock/release")
    @SaCheckPermission("oa:kb-page:write")
    public R<Void> releaseEditLock(@PathVariable("pageId") Long pageId) {
        kbSpaceService.releaseEditLock(pageId);
        return R.ok();
    }

    // ==================== 划词批注与讨论串 ====================

    @GetMapping("/pages/{pageId}/comments")
    @SaCheckPermission("oa:kb-page:read")
    public R<List<KbPageCommentVO>> listComments(@PathVariable("pageId") Long pageId) {
        return R.ok(kbSpaceService.listComments(pageId));
    }

    @SysLog("发表知识文档批注")
    @RepeatSubmit
    @PostMapping("/pages/{pageId}/comments")
    @SaCheckPermission("oa:kb-page:comment")
    public R<KbPageCommentVO> createComment(@PathVariable("pageId") Long pageId,
                                            @Valid @RequestBody KbPageCommentCreateDTO request) {
        return R.ok(kbSpaceService.createComment(pageId, request));
    }

    @SysLog("标记知识文档批注已解决")
    @RepeatSubmit.Disabled
    @PostMapping("/pages/{pageId}/comments/{commentId}/resolve")
    @SaCheckPermission("oa:kb-page:comment")
    public R<KbPageCommentVO> resolveComment(@PathVariable("pageId") Long pageId,
                                             @PathVariable("commentId") Long commentId) {
        return R.ok(kbSpaceService.resolveComment(pageId, commentId, true));
    }

    @SysLog("重开知识文档批注")
    @RepeatSubmit.Disabled
    @PostMapping("/pages/{pageId}/comments/{commentId}/reopen")
    @SaCheckPermission("oa:kb-page:comment")
    public R<KbPageCommentVO> reopenComment(@PathVariable("pageId") Long pageId,
                                            @PathVariable("commentId") Long commentId) {
        return R.ok(kbSpaceService.resolveComment(pageId, commentId, false));
    }

    @SysLog("删除知识文档批注")
    @DeleteMapping("/pages/{pageId}/comments/{commentId}")
    @SaCheckPermission("oa:kb-page:comment")
    public R<Void> deleteComment(@PathVariable("pageId") Long pageId,
                                 @PathVariable("commentId") Long commentId) {
        kbSpaceService.deleteComment(pageId, commentId);
        return R.ok();
    }

    // ==================== 强制必读制度签收与催办 ====================

    @SysLog("签收强制必读知识制度")
    @RepeatSubmit.Disabled
    @PostMapping("/pages/{pageId}/mandatory/ack")
    @SaCheckPermission("oa:kb-page:read")
    public R<KbReadReceiptVO> acknowledgeMandatoryRead(@PathVariable("pageId") Long pageId) {
        return R.ok(kbSpaceService.acknowledgeMandatoryRead(pageId));
    }

    @GetMapping("/pages/{pageId}/mandatory/stats")
    @SaCheckPermission("oa:kb-page:mandatory")
    public R<KbMandatoryStatsVO> getMandatoryStats(@PathVariable("pageId") Long pageId) {
        return R.ok(kbSpaceService.getMandatoryStats(pageId));
    }

    @SysLog("催办必读制度未签收人员")
    @RepeatSubmit
    @PostMapping("/pages/{pageId}/mandatory/remind")
    @SaCheckPermission("oa:kb-page:mandatory")
    public R<KbRemindResultVO> remindMandatoryUnread(@PathVariable("pageId") Long pageId,
                                                     @Valid @RequestBody(required = false) KbMandatoryRemindDTO request) {
        return R.ok(kbSpaceService.remindMandatoryUnread(pageId, request));
    }
}
