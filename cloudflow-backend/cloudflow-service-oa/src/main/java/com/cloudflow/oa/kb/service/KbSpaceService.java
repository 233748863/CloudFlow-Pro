package com.cloudflow.oa.kb.service;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.message.api.MessageSendRequest;
import com.cloudflow.common.message.api.MessageSender;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.oa.kb.dto.KbMandatoryRemindDTO;
import com.cloudflow.oa.kb.dto.KbPageCommentCreateDTO;
import com.cloudflow.oa.kb.dto.KbPageCreateDTO;
import com.cloudflow.oa.kb.dto.KbPageMoveDTO;
import com.cloudflow.oa.kb.dto.KbPagePermissionConfigDTO;
import com.cloudflow.oa.kb.dto.KbPagePublishDTO;
import com.cloudflow.oa.kb.dto.KbPageUpdateDTO;
import com.cloudflow.oa.kb.dto.KbPermissionEntryDTO;
import com.cloudflow.oa.kb.dto.KbSpaceMemberConfigDTO;
import com.cloudflow.oa.kb.dto.KbSpaceSaveDTO;
import com.cloudflow.oa.kb.entity.OaKbPage;
import com.cloudflow.oa.kb.entity.OaKbPageComment;
import com.cloudflow.oa.kb.entity.OaKbPagePermission;
import com.cloudflow.oa.kb.entity.OaKbReadReceipt;
import com.cloudflow.oa.kb.entity.OaKbSpace;
import com.cloudflow.oa.kb.entity.OaKbSpaceMember;
import com.cloudflow.oa.kb.enums.KbRoleLevel;
import com.cloudflow.oa.kb.enums.KbVisibilityMode;
import com.cloudflow.oa.kb.mapper.OaKbPageCommentMapper;
import com.cloudflow.oa.kb.mapper.OaKbPageLinkMapper;
import com.cloudflow.oa.kb.mapper.OaKbPageMapper;
import com.cloudflow.oa.kb.mapper.OaKbPagePermissionMapper;
import com.cloudflow.oa.kb.mapper.OaKbReadReceiptMapper;
import com.cloudflow.oa.kb.mapper.OaKbSpaceMapper;
import com.cloudflow.oa.kb.mapper.OaKbSpaceMemberMapper;
import com.cloudflow.oa.kb.vo.KbEditLockVO;
import com.cloudflow.oa.kb.vo.KbMandatoryStatsVO;
import com.cloudflow.oa.kb.vo.KbMandatoryTodoVO;
import com.cloudflow.oa.kb.vo.KbPageCommentVO;
import com.cloudflow.oa.kb.vo.KbPageDetailVO;
import com.cloudflow.oa.kb.vo.KbPageLinkVO;
import com.cloudflow.oa.kb.vo.KbPagePermissionDetailVO;
import com.cloudflow.oa.kb.vo.KbPageSearchItemVO;
import com.cloudflow.oa.kb.vo.KbPageTreeNodeVO;
import com.cloudflow.oa.kb.vo.KbPermissionEntryVO;
import com.cloudflow.oa.kb.vo.KbReadReceiptVO;
import com.cloudflow.oa.kb.vo.KbRemindResultVO;
import com.cloudflow.oa.kb.vo.KbSnippetVO;
import com.cloudflow.oa.kb.vo.KbSpaceCountVO;
import com.cloudflow.oa.kb.vo.KbSpaceVO;
import com.cloudflow.oa.kb.vo.KbSpaceWorkspaceVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 现代协作知识空间核心应用服务（空间、无限层级树、权限评估、双向链接、批注、必读签收与话术检索）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KbSpaceService {

    private static final Set<String> VALID_SUBJECT_TYPES = Set.of("USER", "DEPT", "ROLE");
    private static final Set<String> VALID_PERMISSION_MODES = Set.of("INHERIT", "CUSTOM");
    private static final Set<String> VALID_MANDATORY_SCOPES = Set.of("ALL", "DEPT", "USER");

    private final OaKbSpaceMapper spaceMapper;
    private final OaKbSpaceMemberMapper spaceMemberMapper;
    private final OaKbPageMapper pageMapper;
    private final OaKbPagePermissionMapper pagePermissionMapper;
    private final OaKbPageLinkMapper pageLinkMapper;
    private final OaKbPageCommentMapper pageCommentMapper;
    private final OaKbReadReceiptMapper readReceiptMapper;
    private final KbPermissionEvaluator permissionEvaluator;
    private final KbLinkExtractorService linkExtractorService;
    private final KbMandatoryReadService mandatoryReadService;
    private final KbEditLockService editLockService;
    private final KbHtmlSanitizer htmlSanitizer;
    private final MessageSender messageSender;

    // ==================== 知识空间管理 ====================

    public List<KbSpaceVO> listAccessibleSpaces() {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        List<OaKbSpace> spaces = spaceMapper.selectActiveByTenant(user.getTenantId());
        if (spaces == null || spaces.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> spaceIds = spaces.stream().map(OaKbSpace::getSpaceId).toList();
        Map<Long, List<OaKbSpaceMember>> membersBySpace = groupSpaceMembers(
                spaceMemberMapper.selectByTenantAndSpaceIds(user.getTenantId(), spaceIds));
        Map<Long, Integer> pageCounts = toCountMap(pageMapper.countBySpaceIds(user.getTenantId(), spaceIds));
        Map<Long, Integer> pendingCounts = toCountMap(
                readReceiptMapper.countPendingBySpaceForUser(user.getTenantId(), user.getUserId(), spaceIds));

        List<KbSpaceVO> result = new ArrayList<>();
        for (OaKbSpace space : spaces) {
            List<OaKbSpaceMember> members = membersBySpace.getOrDefault(space.getSpaceId(), Collections.emptyList());
            KbRoleLevel spaceRole = permissionEvaluator.evaluateSpaceRole(user, space, members);
            if (!permissionEvaluator.canRead(spaceRole)) {
                if (!hasAnyReadablePageInSpace(user, space, members)) {
                    continue;
                }
                spaceRole = KbRoleLevel.VIEWER;
            }
            result.add(toSpaceVO(
                    space,
                    spaceRole,
                    pageCounts.getOrDefault(space.getSpaceId(), 0),
                    pendingCounts.getOrDefault(space.getSpaceId(), 0)
            ));
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public KbSpaceVO createSpace(KbSpaceSaveDTO dto) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        String spaceKey = normalizeSpaceKey(dto.getSpaceKey());
        OaKbSpace duplicate = spaceMapper.selectByKeyAndTenant(user.getTenantId(), spaceKey);
        if (duplicate != null) {
            throw new ServiceException("空间标识键已存在: " + spaceKey, 409);
        }
        KbVisibilityMode visibilityMode = KbVisibilityMode.fromCode(dto.getVisibilityMode());
        LocalDateTime now = LocalDateTime.now();

        OaKbSpace space = new OaKbSpace();
        space.setTenantId(user.getTenantId());
        space.setSpaceKey(spaceKey);
        space.setSpaceName(dto.getSpaceName().trim());
        space.setIcon(StringUtils.hasText(dto.getIcon()) ? dto.getIcon().trim() : "book");
        space.setDescription(dto.getDescription() != null ? dto.getDescription().trim() : "");
        space.setVisibilityMode(visibilityMode.name());
        space.setOwnerId(user.getUserId());
        space.setOwnerName(user.getUserName());
        space.setSortNo(dto.getSortNo() != null ? dto.getSortNo() : 0);
        space.setStatus("ACTIVE");
        space.setDeleted(0);
        space.setVersion(0);
        space.setCreateBy(user.getUserName());
        space.setCreateTime(now);
        space.setUpdateBy(user.getUserName());
        space.setUpdateTime(now);
        spaceMapper.insert(space);

        OaKbSpaceMember ownerMember = new OaKbSpaceMember();
        ownerMember.setTenantId(user.getTenantId());
        ownerMember.setSpaceId(space.getSpaceId());
        ownerMember.setSubjectType("USER");
        ownerMember.setSubjectId(user.getUserId());
        ownerMember.setSubjectName(user.getUserName());
        ownerMember.setRoleLevel(KbRoleLevel.ADMIN.name());
        ownerMember.setDeleted(0);
        ownerMember.setVersion(0);
        ownerMember.setCreateBy(user.getUserName());
        ownerMember.setCreateTime(now);
        ownerMember.setUpdateBy(user.getUserName());
        ownerMember.setUpdateTime(now);
        spaceMemberMapper.batchInsert(List.of(ownerMember));

        return toSpaceVO(space, KbRoleLevel.ADMIN, 0, 0);
    }

    @Transactional(rollbackFor = Exception.class)
    public KbSpaceVO updateSpace(Long spaceId, KbSpaceSaveDTO dto) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbSpace existing = requireSpace(user.getTenantId(), spaceId);
        List<OaKbSpaceMember> members = spaceMemberMapper.selectBySpaceId(user.getTenantId(), spaceId);
        KbRoleLevel role = permissionEvaluator.evaluateSpaceRole(user, existing, members);
        if (!permissionEvaluator.canAdmin(role)) {
            throw new ServiceException("仅空间管理员可修改知识空间设置", 403);
        }
        KbVisibilityMode visibilityMode = KbVisibilityMode.fromCode(
                StringUtils.hasText(dto.getVisibilityMode()) ? dto.getVisibilityMode() : existing.getVisibilityMode());
        String status = StringUtils.hasText(dto.getStatus()) ? dto.getStatus().trim().toUpperCase(Locale.ROOT) : existing.getStatus();
        if (!"ACTIVE".equals(status) && !"ARCHIVED".equals(status)) {
            throw new ServiceException("空间状态只能为 ACTIVE 或 ARCHIVED", 400);
        }
        LocalDateTime now = LocalDateTime.now();
        existing.setSpaceName(dto.getSpaceName().trim());
        existing.setIcon(StringUtils.hasText(dto.getIcon()) ? dto.getIcon().trim() : existing.getIcon());
        existing.setDescription(dto.getDescription() != null ? dto.getDescription().trim() : existing.getDescription());
        existing.setVisibilityMode(visibilityMode.name());
        existing.setSortNo(dto.getSortNo() != null ? dto.getSortNo() : existing.getSortNo());
        existing.setStatus(status);
        existing.setUpdateBy(user.getUserName());
        existing.setUpdateTime(now);

        Integer expectedVersion = dto.getVersion() != null ? dto.getVersion() : existing.getVersion();
        int updated = spaceMapper.updateSpaceWithOptimisticLock(existing, expectedVersion);
        if (updated != 1) {
            throw new ServiceException("知识空间已被他人修改，请刷新后重试", 409);
        }
        OaKbSpace reloaded = requireSpace(user.getTenantId(), spaceId);
        Map<Long, Integer> counts = toCountMap(pageMapper.countBySpaceIds(user.getTenantId(), List.of(spaceId)));
        return toSpaceVO(reloaded, role, counts.getOrDefault(spaceId, 0), 0);
    }

    @Audit(name = "删除知识空间", spel = "#spaceId", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteSpace(Long spaceId) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbSpace existing = requireSpace(user.getTenantId(), spaceId);
        List<OaKbSpaceMember> members = spaceMemberMapper.selectBySpaceId(user.getTenantId(), spaceId);
        KbRoleLevel role = permissionEvaluator.evaluateSpaceRole(user, existing, members);
        if (!permissionEvaluator.canAdmin(role)) {
            throw new ServiceException("仅空间管理员可删除知识空间", 403);
        }
        spaceMapper.softDeleteSpace(user.getTenantId(), spaceId, user.getUserName(), LocalDateTime.now());
    }

    public List<KbPermissionEntryVO> listSpaceMembers(Long spaceId) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbSpace space = requireSpace(user.getTenantId(), spaceId);
        List<OaKbSpaceMember> members = spaceMemberMapper.selectBySpaceId(user.getTenantId(), spaceId);
        KbRoleLevel role = permissionEvaluator.evaluateSpaceRole(user, space, members);
        if (!permissionEvaluator.canRead(role)) {
            throw new ServiceException("无权查看该知识空间成员权限", 403);
        }
        return members.stream().map(this::toSpaceMemberVO).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public List<KbPermissionEntryVO> saveSpaceMembers(Long spaceId, KbSpaceMemberConfigDTO dto) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbSpace space = requireSpace(user.getTenantId(), spaceId);
        List<OaKbSpaceMember> existingMembers = spaceMemberMapper.selectBySpaceId(user.getTenantId(), spaceId);
        KbRoleLevel role = permissionEvaluator.evaluateSpaceRole(user, space, existingMembers);
        if (!permissionEvaluator.canAdmin(role)) {
            throw new ServiceException("仅空间管理员可配置成员权限", 403);
        }
        List<KbPermissionEntryDTO> sanitized = sanitizePermissionEntries(dto != null ? dto.getMembers() : null);
        LocalDateTime now = LocalDateTime.now();
        List<OaKbSpaceMember> rows = new ArrayList<>();
        for (KbPermissionEntryDTO entry : sanitized) {
            OaKbSpaceMember member = new OaKbSpaceMember();
            member.setTenantId(user.getTenantId());
            member.setSpaceId(spaceId);
            member.setSubjectType(entry.getSubjectType());
            member.setSubjectId(entry.getSubjectId());
            member.setSubjectName(entry.getSubjectName());
            member.setRoleLevel(entry.getRoleLevel());
            member.setDeleted(0);
            member.setVersion(0);
            member.setCreateBy(user.getUserName());
            member.setCreateTime(now);
            member.setUpdateBy(user.getUserName());
            member.setUpdateTime(now);
            rows.add(member);
        }
        spaceMemberMapper.deleteBySpaceId(user.getTenantId(), spaceId);
        if (!rows.isEmpty()) {
            spaceMemberMapper.batchInsert(rows);
        }
        return spaceMemberMapper.selectBySpaceId(user.getTenantId(), spaceId)
                .stream()
                .map(this::toSpaceMemberVO)
                .toList();
    }

    public KbSpaceWorkspaceVO getWorkspace(Long spaceId) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbSpace space = requireSpace(user.getTenantId(), spaceId);
        List<OaKbSpaceMember> members = spaceMemberMapper.selectBySpaceId(user.getTenantId(), spaceId);
        KbRoleLevel spaceRole = permissionEvaluator.evaluateSpaceRole(user, space, members);

        List<OaKbPage> allPages = pageMapper.selectBySpaceId(user.getTenantId(), spaceId);
        Map<Long, OaKbPage> pagesById = indexPages(allPages);
        Map<Long, List<OaKbPagePermission>> permsByPageId = loadPermissionsByPageIds(user.getTenantId(), allPages);

        List<OaKbPage> visiblePages = new ArrayList<>();
        Map<Long, KbRoleLevel> roleByPageId = new HashMap<>();
        for (OaKbPage page : allPages) {
            KbRoleLevel pageRole = permissionEvaluator.evaluatePageRole(
                    user, space, members, page, pagesById, permsByPageId);
            if (permissionEvaluator.canRead(pageRole)) {
                visiblePages.add(page);
                roleByPageId.put(page.getPageId(), pageRole);
            }
        }
        if (!permissionEvaluator.canRead(spaceRole) && visiblePages.isEmpty()) {
            throw new ServiceException("无权访问该知识空间", 403);
        }

        Map<Long, String> ackStatusByPageId = loadMyAckStatus(user, visiblePages);
        int pendingMandatory = 0;
        Map<Long, KbPageTreeNodeVO> nodeMap = new LinkedHashMap<>();
        for (OaKbPage page : visiblePages) {
            KbPageTreeNodeVO node = new KbPageTreeNodeVO();
            node.setPageId(page.getPageId());
            node.setSpaceId(page.getSpaceId());
            node.setParentPageId(page.getParentPageId());
            node.setTreePath(page.getTreePath());
            node.setTitle(page.getTitle());
            node.setStatus(page.getStatus());
            node.setPermissionMode(page.getPermissionMode());
            node.setMandatoryReadFlag(page.getMandatoryReadFlag());
            node.setCrmSnippetFlag(page.getCrmSnippetFlag());
            node.setSortNo(page.getSortNo());
            node.setCurrentVersionNo(page.getCurrentVersionNo());
            node.setEffectiveRole(roleByPageId.get(page.getPageId()).name());
            String ackStatus = ackStatusByPageId.get(page.getPageId());
            node.setAckStatus(ackStatus);
            node.setUpdateTime(page.getUpdateTime());
            nodeMap.put(page.getPageId(), node);
            if (Integer.valueOf(1).equals(page.getMandatoryReadFlag())
                    && "PUBLISHED".equalsIgnoreCase(page.getStatus())
                    && KbMandatoryReadService.ACK_PENDING.equalsIgnoreCase(ackStatus)) {
                pendingMandatory++;
            }
        }

        List<KbPageTreeNodeVO> roots = new ArrayList<>();
        for (KbPageTreeNodeVO node : nodeMap.values()) {
            Long parentId = node.getParentPageId();
            if (parentId != null && parentId > 0L && nodeMap.containsKey(parentId)) {
                nodeMap.get(parentId).getChildren().add(node);
            } else {
                roots.add(node);
            }
        }
        sortTreeNodes(roots);

        KbRoleLevel resolvedSpaceRole = permissionEvaluator.canRead(spaceRole) ? spaceRole : KbRoleLevel.VIEWER;
        KbSpaceWorkspaceVO workspace = new KbSpaceWorkspaceVO();
        workspace.setSpace(toSpaceVO(space, resolvedSpaceRole, visiblePages.size(), pendingMandatory));
        workspace.setEffectiveRole(resolvedSpaceRole.name());
        workspace.setPendingMandatoryCount(pendingMandatory);
        workspace.setTotalPageCount(visiblePages.size());
        workspace.setTree(roots);
        return workspace;
    }

    // ==================== 知识页面 CRUD 与文档树维护 ====================

    @Transactional(rollbackFor = Exception.class)
    public KbPageDetailVO createPage(KbPageCreateDTO dto) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbSpace space = requireSpace(user.getTenantId(), dto.getSpaceId());
        List<OaKbSpaceMember> members = spaceMemberMapper.selectBySpaceId(user.getTenantId(), space.getSpaceId());
        List<OaKbPage> spacePages = pageMapper.selectBySpaceId(user.getTenantId(), space.getSpaceId());
        Map<Long, OaKbPage> pagesById = indexPages(spacePages);
        Map<Long, List<OaKbPagePermission>> permsByPageId = loadPermissionsByPageIds(user.getTenantId(), spacePages);

        Long parentPageId = dto.getParentPageId() != null && dto.getParentPageId() > 0L ? dto.getParentPageId() : 0L;
        OaKbPage parentPage = null;
        KbRoleLevel effectiveRole;
        if (parentPageId > 0L) {
            parentPage = pagesById.get(parentPageId);
            if (parentPage == null) {
                throw new ServiceException("指定的父页面不存在", 404);
            }
            effectiveRole = permissionEvaluator.evaluatePageRole(user, space, members, parentPage, pagesById, permsByPageId);
        } else {
            effectiveRole = permissionEvaluator.evaluateSpaceRole(user, space, members);
        }
        if (!permissionEvaluator.canEdit(effectiveRole)) {
            throw new ServiceException("无权在此位置新建知识文档", 403);
        }

        String permissionMode = StringUtils.hasText(dto.getPermissionMode())
                ? dto.getPermissionMode().trim().toUpperCase(Locale.ROOT)
                : "INHERIT";
        if (!VALID_PERMISSION_MODES.contains(permissionMode)) {
            throw new ServiceException("页面权限模式只能为 INHERIT 或 CUSTOM", 400);
        }
        if ("CUSTOM".equals(permissionMode) && !permissionEvaluator.canAdmin(effectiveRole)) {
            permissionMode = "INHERIT";
        }

        String sanitizedHtml = htmlSanitizer.sanitizeHtml(dto.getContentHtml());
        String contentPlain = htmlSanitizer.extractPlainText(dto.getContentPlain(), sanitizedHtml);
        Integer maxSort = pageMapper.selectMaxSortNo(user.getTenantId(), space.getSpaceId(), parentPageId);
        int sortNo = dto.getSortNo() != null ? dto.getSortNo() : (maxSort != null ? maxSort + 10 : 10);
        LocalDateTime now = LocalDateTime.now();

        OaKbPage page = new OaKbPage();
        page.setTenantId(user.getTenantId());
        page.setSpaceId(space.getSpaceId());
        page.setParentPageId(parentPageId);
        page.setTreePath("/");
        page.setTitle(dto.getTitle().trim());
        page.setSummary(dto.getSummary() != null ? dto.getSummary().trim() : "");
        page.setContentJson(dto.getContentJson());
        page.setContentHtml(sanitizedHtml);
        page.setContentPlain(contentPlain);
        page.setPermissionMode(permissionMode);
        page.setMandatoryReadFlag(0);
        page.setCrmSnippetFlag(Integer.valueOf(1).equals(dto.getCrmSnippetFlag()) ? 1 : 0);
        page.setExternalVisibleFlag(Integer.valueOf(1).equals(dto.getExternalVisibleFlag()) ? 1 : 0);
        page.setStatus("DRAFT");
        page.setSortNo(sortNo);
        page.setCurrentVersionNo(1);
        page.setAuthorId(user.getUserId());
        page.setAuthorName(user.getUserName());
        page.setDeleted(0);
        page.setVersion(0);
        page.setCreateBy(user.getUserName());
        page.setCreateTime(now);
        page.setUpdateBy(user.getUserName());
        page.setUpdateTime(now);
        pageMapper.insert(page);

        String treePath = parentPage == null
                ? "/" + page.getPageId() + "/"
                : normalizeTreePath(parentPage.getTreePath()) + page.getPageId() + "/";
        pageMapper.updateTreePath(user.getTenantId(), page.getPageId(), treePath, user.getUserName(), now);

        linkExtractorService.refreshLinks(
                user.getTenantId(),
                page.getPageId(),
                page.getContentJson(),
                page.getContentHtml(),
                page.getContentPlain(),
                dto.getLinkTargets(),
                user.getUserName()
        );
        return getPageDetail(page.getPageId());
    }

    public KbPageDetailVO getPageDetail(Long pageId) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbPage page = requirePage(user.getTenantId(), pageId);
        OaKbSpace space = requireSpace(user.getTenantId(), page.getSpaceId());
        KbRoleLevel role = evaluateSinglePageRole(user, space, page);
        if (!permissionEvaluator.canRead(role)) {
            throw new ServiceException("无权查看该知识文档", 403);
        }
        return assemblePageDetail(user, space, page, role);
    }

    public KbPageDetailVO getPageByLegacyDocId(Long legacyDocId) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbPage page = pageMapper.selectByLegacyDocId(user.getTenantId(), legacyDocId);
        if (page == null) {
            throw new ServiceException("未找到对应映射的知识空间文档", 404);
        }
        return getPageDetail(page.getPageId());
    }

    @Transactional(rollbackFor = Exception.class)
    public KbPageDetailVO updatePage(Long pageId, KbPageUpdateDTO dto) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbPage page = requirePage(user.getTenantId(), pageId);
        OaKbSpace space = requireSpace(user.getTenantId(), page.getSpaceId());
        KbRoleLevel role = evaluateSinglePageRole(user, space, page);
        if (!permissionEvaluator.canEdit(role)) {
            throw new ServiceException("无权编辑该知识文档", 403);
        }
        Integer expectedVersion = dto.getVersion() != null ? dto.getVersion() : page.getVersion();
        if (dto.getVersion() != null && !Objects.equals(dto.getVersion(), page.getVersion())) {
            throw new ServiceException("文档已被他人更新，请刷新最新版本后重试", 409);
        }

        String sanitizedHtml = htmlSanitizer.sanitizeHtml(dto.getContentHtml());
        String contentPlain = htmlSanitizer.extractPlainText(dto.getContentPlain(), sanitizedHtml);
        LocalDateTime now = LocalDateTime.now();

        page.setTitle(dto.getTitle().trim());
        page.setSummary(dto.getSummary() != null ? dto.getSummary().trim() : "");
        page.setContentJson(dto.getContentJson());
        page.setContentHtml(sanitizedHtml);
        page.setContentPlain(contentPlain);
        if (dto.getCrmSnippetFlag() != null) {
            page.setCrmSnippetFlag(Integer.valueOf(1).equals(dto.getCrmSnippetFlag()) ? 1 : 0);
        }
        if (dto.getExternalVisibleFlag() != null) {
            page.setExternalVisibleFlag(Integer.valueOf(1).equals(dto.getExternalVisibleFlag()) ? 1 : 0);
        }
        if (dto.getMandatoryReadFlag() != null) {
            applyMandatoryConfig(page, dto.getMandatoryReadFlag(), dto.getMandatoryScopeType(),
                    dto.getMandatoryScopeIds(), dto.getReadDeadline());
        }
        boolean shouldPublish = Boolean.TRUE.equals(dto.getPublish());
        if (shouldPublish) {
            int nextVersionNo = "PUBLISHED".equalsIgnoreCase(page.getStatus())
                    ? (page.getCurrentVersionNo() != null ? page.getCurrentVersionNo() + 1 : 2)
                    : (page.getCurrentVersionNo() != null && page.getCurrentVersionNo() > 0 ? page.getCurrentVersionNo() : 1);
            page.setStatus("PUBLISHED");
            page.setCurrentVersionNo(nextVersionNo);
            page.setPublishTime(now);
        }
        page.setUpdateBy(user.getUserName());
        page.setUpdateTime(now);

        int updated = pageMapper.updatePageWithOptimisticLock(page, expectedVersion);
        if (updated != 1) {
            throw new ServiceException("文档已被他人更新，请刷新最新版本后重试", 409);
        }

        linkExtractorService.refreshLinks(
                user.getTenantId(),
                page.getPageId(),
                page.getContentJson(),
                page.getContentHtml(),
                page.getContentPlain(),
                dto.getLinkTargets(),
                user.getUserName()
        );
        if (shouldPublish && Integer.valueOf(1).equals(page.getMandatoryReadFlag())) {
            mandatoryReadService.generateReceiptsForPublishedPage(user, page);
        }
        OaKbPage reloaded = requirePage(user.getTenantId(), pageId);
        return assemblePageDetail(user, space, reloaded, role);
    }

    @Transactional(rollbackFor = Exception.class)
    public KbPageDetailVO publishPage(Long pageId, KbPagePublishDTO dto) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbPage page = requirePage(user.getTenantId(), pageId);
        OaKbSpace space = requireSpace(user.getTenantId(), page.getSpaceId());
        KbRoleLevel role = evaluateSinglePageRole(user, space, page);
        if (!permissionEvaluator.canEdit(role)) {
            throw new ServiceException("无权发布该知识文档", 403);
        }
        Integer expectedVersion = dto != null && dto.getVersion() != null ? dto.getVersion() : page.getVersion();
        if (dto != null && dto.getVersion() != null && !Objects.equals(dto.getVersion(), page.getVersion())) {
            throw new ServiceException("文档版本已变化，请刷新后再发布", 409);
        }

        LocalDateTime now = LocalDateTime.now();
        int nextVersionNo = "PUBLISHED".equalsIgnoreCase(page.getStatus())
                ? (page.getCurrentVersionNo() != null ? page.getCurrentVersionNo() + 1 : 2)
                : (page.getCurrentVersionNo() != null && page.getCurrentVersionNo() > 0 ? page.getCurrentVersionNo() : 1);
        page.setStatus("PUBLISHED");
        page.setCurrentVersionNo(nextVersionNo);
        page.setPublishTime(now);
        if (dto != null) {
            if (dto.getCrmSnippetFlag() != null) {
                page.setCrmSnippetFlag(Integer.valueOf(1).equals(dto.getCrmSnippetFlag()) ? 1 : 0);
            }
            if (dto.getExternalVisibleFlag() != null) {
                page.setExternalVisibleFlag(Integer.valueOf(1).equals(dto.getExternalVisibleFlag()) ? 1 : 0);
            }
            if (dto.getMandatoryReadFlag() != null) {
                applyMandatoryConfig(page, dto.getMandatoryReadFlag(), dto.getMandatoryScopeType(),
                        dto.getMandatoryScopeIds(), dto.getReadDeadline());
            }
        }
        page.setUpdateBy(user.getUserName());
        page.setUpdateTime(now);

        int updated = pageMapper.updatePageWithOptimisticLock(page, expectedVersion);
        if (updated != 1) {
            throw new ServiceException("文档版本已变化，请刷新后再发布", 409);
        }
        OaKbPage reloaded = requirePage(user.getTenantId(), pageId);
        if (Integer.valueOf(1).equals(reloaded.getMandatoryReadFlag())) {
            mandatoryReadService.generateReceiptsForPublishedPage(user, reloaded);
        }
        return assemblePageDetail(user, space, reloaded, role);
    }

    @Transactional(rollbackFor = Exception.class)
    public KbPageDetailVO movePage(Long pageId, KbPageMoveDTO dto) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbPage page = requirePage(user.getTenantId(), pageId);
        OaKbSpace sourceSpace = requireSpace(user.getTenantId(), page.getSpaceId());
        KbRoleLevel sourceRole = evaluateSinglePageRole(user, sourceSpace, page);
        if (!permissionEvaluator.canEdit(sourceRole)) {
            throw new ServiceException("无权移动该知识文档", 403);
        }

        Long targetSpaceId = dto.getTargetSpaceId() != null ? dto.getTargetSpaceId() : page.getSpaceId();
        Long targetParentId = dto.getTargetParentPageId() != null && dto.getTargetParentPageId() > 0L
                ? dto.getTargetParentPageId()
                : 0L;

        if (Objects.equals(targetParentId, pageId)) {
            throw new ServiceException("不能将文档移动到自身下", 400);
        }

        OaKbSpace targetSpace = Objects.equals(targetSpaceId, sourceSpace.getSpaceId())
                ? sourceSpace
                : requireSpace(user.getTenantId(), targetSpaceId);
        if (!Objects.equals(targetSpace.getSpaceId(), sourceSpace.getSpaceId())) {
            List<OaKbSpaceMember> targetMembers = spaceMemberMapper.selectBySpaceId(user.getTenantId(), targetSpace.getSpaceId());
            KbRoleLevel targetSpaceRole = permissionEvaluator.evaluateSpaceRole(user, targetSpace, targetMembers);
            if (!permissionEvaluator.canEdit(targetSpaceRole)) {
                throw new ServiceException("无权将文档移动到目标知识空间", 403);
            }
        }

        OaKbPage targetParent = null;
        if (targetParentId > 0L) {
            targetParent = requirePage(user.getTenantId(), targetParentId);
            if (!Objects.equals(targetParent.getSpaceId(), targetSpace.getSpaceId())) {
                throw new ServiceException("目标父页面不属于指定知识空间", 400);
            }
            String parentPath = normalizeTreePath(targetParent.getTreePath());
            if (parentPath.contains("/" + pageId + "/")) {
                throw new ServiceException("不能将文档移动到其子文档下，禁止循环层级", 400);
            }
            KbRoleLevel targetParentRole = evaluateSinglePageRole(user, targetSpace, targetParent);
            if (!permissionEvaluator.canEdit(targetParentRole)) {
                throw new ServiceException("无权移动到目标父文档下", 403);
            }
        }

        String oldTreePath = normalizeTreePath(page.getTreePath());
        String newTreePath = targetParent == null
                ? "/" + pageId + "/"
                : normalizeTreePath(targetParent.getTreePath()) + pageId + "/";
        Integer maxSort = pageMapper.selectMaxSortNo(user.getTenantId(), targetSpace.getSpaceId(), targetParentId);
        int sortNo = dto.getSortNo() != null ? dto.getSortNo() : (maxSort != null ? maxSort + 10 : 10);
        LocalDateTime now = LocalDateTime.now();

        List<OaKbPage> subtree = pageMapper.selectByTreePathPrefix(user.getTenantId(), sourceSpace.getSpaceId(), oldTreePath);
        int moved = pageMapper.updateTreeLocation(
                user.getTenantId(),
                pageId,
                targetSpace.getSpaceId(),
                targetParentId,
                newTreePath,
                sortNo,
                dto.getVersion(),
                user.getUserName(),
                now
        );
        if (moved != 1) {
            throw new ServiceException("文档已被他人修改，请刷新后重试移动", 409);
        }

        if (subtree != null) {
            for (OaKbPage descendant : subtree) {
                if (descendant == null || Objects.equals(descendant.getPageId(), pageId)) {
                    continue;
                }
                String descPath = normalizeTreePath(descendant.getTreePath());
                String suffix = descPath.startsWith(oldTreePath)
                        ? descPath.substring(oldTreePath.length())
                        : descendant.getPageId() + "/";
                String updatedDescPath = newTreePath + suffix;
                pageMapper.updateDescendantTreePath(
                        user.getTenantId(),
                        descendant.getPageId(),
                        targetSpace.getSpaceId(),
                        updatedDescPath,
                        user.getUserName(),
                        now
                );
            }
        }

        return getPageDetail(pageId);
    }

    @Audit(name = "删除知识文档页", spel = "#pageId", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deletePage(Long pageId) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbPage page = requirePage(user.getTenantId(), pageId);
        OaKbSpace space = requireSpace(user.getTenantId(), page.getSpaceId());
        KbRoleLevel role = evaluateSinglePageRole(user, space, page);
        if (!permissionEvaluator.canEdit(role)) {
            throw new ServiceException("无权删除该知识文档", 403);
        }
        String prefix = normalizeTreePath(page.getTreePath());
        List<OaKbPage> subtree = pageMapper.selectByTreePathPrefix(user.getTenantId(), page.getSpaceId(), prefix);
        Set<Long> idsToDelete = new LinkedHashSet<>();
        idsToDelete.add(pageId);
        if (subtree != null) {
            for (OaKbPage item : subtree) {
                if (item != null && item.getPageId() != null) {
                    idsToDelete.add(item.getPageId());
                }
            }
        }
        List<Long> idList = new ArrayList<>(idsToDelete);
        pageMapper.softDeletePages(user.getTenantId(), idList, user.getUserName(), LocalDateTime.now());
        pageLinkMapper.deleteByPageIds(user.getTenantId(), idList);
        editLockService.release(user.getTenantId(), pageId, user.getUserId());
    }

    // ==================== 页面级自定义权限 ====================

    public KbPagePermissionDetailVO getPagePermissions(Long pageId) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbPage page = requirePage(user.getTenantId(), pageId);
        OaKbSpace space = requireSpace(user.getTenantId(), page.getSpaceId());
        KbRoleLevel role = evaluateSinglePageRole(user, space, page);
        if (!permissionEvaluator.canRead(role)) {
            throw new ServiceException("无权查看该文档权限", 403);
        }
        List<OaKbPagePermission> perms = pagePermissionMapper.selectByPageId(user.getTenantId(), pageId);
        KbPagePermissionDetailVO vo = new KbPagePermissionDetailVO();
        vo.setPageId(pageId);
        vo.setPermissionMode(page.getPermissionMode());
        vo.setEffectiveRole(role.name());
        vo.setEntries(perms.stream().map(this::toPagePermVO).toList());
        return vo;
    }

    @Transactional(rollbackFor = Exception.class)
    public KbPagePermissionDetailVO savePagePermissions(Long pageId, KbPagePermissionConfigDTO dto) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbPage page = requirePage(user.getTenantId(), pageId);
        OaKbSpace space = requireSpace(user.getTenantId(), page.getSpaceId());
        KbRoleLevel role = evaluateSinglePageRole(user, space, page);
        if (!permissionEvaluator.canAdmin(role)) {
            throw new ServiceException("仅空间或页面管理员可配置文档权限", 403);
        }
        String mode = dto.getPermissionMode().trim().toUpperCase(Locale.ROOT);
        if (!VALID_PERMISSION_MODES.contains(mode)) {
            throw new ServiceException("权限模式只能为 INHERIT 或 CUSTOM", 400);
        }
        LocalDateTime now = LocalDateTime.now();
        pageMapper.updatePermissionMode(user.getTenantId(), pageId, mode, user.getUserName(), now);
        pagePermissionMapper.deleteByPageId(user.getTenantId(), pageId);

        List<KbPermissionEntryDTO> sanitized = sanitizePermissionEntries(dto.getPermissions());
        if (!sanitized.isEmpty()) {
            List<OaKbPagePermission> rows = new ArrayList<>();
            for (KbPermissionEntryDTO entry : sanitized) {
                OaKbPagePermission perm = new OaKbPagePermission();
                perm.setTenantId(user.getTenantId());
                perm.setPageId(pageId);
                perm.setSubjectType(entry.getSubjectType());
                perm.setSubjectId(entry.getSubjectId());
                perm.setSubjectName(entry.getSubjectName());
                perm.setRoleLevel(entry.getRoleLevel());
                perm.setDeleted(0);
                perm.setVersion(0);
                perm.setCreateBy(user.getUserName());
                perm.setCreateTime(now);
                perm.setUpdateBy(user.getUserName());
                perm.setUpdateTime(now);
                rows.add(perm);
            }
            pagePermissionMapper.batchInsert(rows);
        }
        return getPagePermissions(pageId);
    }

    // ==================== 编辑软锁 ====================

    public KbEditLockVO acquireEditLock(Long pageId) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbPage page = requirePage(user.getTenantId(), pageId);
        OaKbSpace space = requireSpace(user.getTenantId(), page.getSpaceId());
        KbRoleLevel role = evaluateSinglePageRole(user, space, page);
        if (!permissionEvaluator.canEdit(role)) {
            throw new ServiceException("无权编辑该知识文档", 403);
        }
        return editLockService.acquireOrRenew(user.getTenantId(), pageId, user.getUserId(), user.getUserName());
    }

    public void releaseEditLock(Long pageId) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        editLockService.release(user.getTenantId(), pageId, user.getUserId());
    }

    // ==================== 全文检索与 [[ 引用候选 ====================

    public List<KbPageSearchItemVO> searchPages(Long spaceId, String keyword, Integer limit) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        int safeLimit = limit == null ? 20 : Math.max(1, Math.min(limit, 50));
        int fetchLimit = Math.min(200, safeLimit * 4);
        String trimmedKeyword = StringUtils.hasText(keyword) ? keyword.trim() : null;
        List<OaKbPage> candidates = pageMapper.searchPages(user.getTenantId(), spaceId, trimmedKeyword, fetchLimit);
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> spaceIds = new LinkedHashSet<>();
        for (OaKbPage page : candidates) {
            if (page.getSpaceId() != null) {
                spaceIds.add(page.getSpaceId());
            }
        }
        Map<Long, OaKbSpace> spaceMap = new HashMap<>();
        Map<Long, List<OaKbSpaceMember>> spaceMembersMap = groupSpaceMembers(
                spaceMemberMapper.selectByTenantAndSpaceIds(user.getTenantId(), new ArrayList<>(spaceIds)));
        Map<Long, Map<Long, OaKbPage>> spacePagesMap = new HashMap<>();
        Set<Long> allLoadedPageIds = new LinkedHashSet<>();
        for (Long sid : spaceIds) {
            OaKbSpace space = spaceMapper.selectByIdAndTenant(user.getTenantId(), sid);
            if (space != null) {
                spaceMap.put(sid, space);
            }
            List<OaKbPage> pages = pageMapper.selectBySpaceId(user.getTenantId(), sid);
            Map<Long, OaKbPage> indexed = indexPages(pages);
            spacePagesMap.put(sid, indexed);
            allLoadedPageIds.addAll(indexed.keySet());
        }
        Map<Long, List<OaKbPagePermission>> permsByPageId = loadPermissionsByIdSet(user.getTenantId(), allLoadedPageIds);

        List<KbPageSearchItemVO> results = new ArrayList<>();
        for (OaKbPage candidate : candidates) {
            OaKbSpace space = spaceMap.get(candidate.getSpaceId());
            if (space == null) {
                continue;
            }
            KbRoleLevel role = permissionEvaluator.evaluatePageRole(
                    user,
                    space,
                    spaceMembersMap.getOrDefault(space.getSpaceId(), Collections.emptyList()),
                    candidate,
                    spacePagesMap.getOrDefault(space.getSpaceId(), Collections.emptyMap()),
                    permsByPageId
            );
            if (!permissionEvaluator.canRead(role)) {
                continue;
            }
            KbPageSearchItemVO vo = new KbPageSearchItemVO();
            vo.setPageId(candidate.getPageId());
            vo.setSpaceId(space.getSpaceId());
            vo.setSpaceName(space.getSpaceName());
            vo.setTitle(candidate.getTitle());
            vo.setSummary(candidate.getSummary());
            vo.setSnippet(htmlSanitizer.buildSnippet(candidate.getContentPlain(), candidate.getSummary(), trimmedKeyword, 120));
            vo.setStatus(candidate.getStatus());
            vo.setCurrentVersionNo(candidate.getCurrentVersionNo());
            vo.setEffectiveRole(role.name());
            vo.setUpdateTime(candidate.getUpdateTime());
            results.add(vo);
            if (results.size() >= safeLimit) {
                break;
            }
        }
        return results;
    }

    // ==================== 划词批注与讨论串 ====================

    public List<KbPageCommentVO> listComments(Long pageId) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbPage page = requirePage(user.getTenantId(), pageId);
        OaKbSpace space = requireSpace(user.getTenantId(), page.getSpaceId());
        KbRoleLevel role = evaluateSinglePageRole(user, space, page);
        if (!permissionEvaluator.canRead(role)) {
            throw new ServiceException("无权查看该文档批注", 403);
        }
        return buildCommentTree(pageCommentMapper.selectByPageId(user.getTenantId(), pageId));
    }

    @Transactional(rollbackFor = Exception.class)
    public KbPageCommentVO createComment(Long pageId, KbPageCommentCreateDTO dto) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbPage page = requirePage(user.getTenantId(), pageId);
        OaKbSpace space = requireSpace(user.getTenantId(), page.getSpaceId());
        KbRoleLevel role = evaluateSinglePageRole(user, space, page);
        if (!permissionEvaluator.canComment(role)) {
            throw new ServiceException("当前权限不足，无法发表批注", 403);
        }
        Long parentCommentId = dto.getParentCommentId() != null && dto.getParentCommentId() > 0L
                ? dto.getParentCommentId()
                : 0L;
        if (parentCommentId > 0L) {
            OaKbPageComment parent = pageCommentMapper.selectByIdAndTenant(user.getTenantId(), parentCommentId);
            if (parent == null || !Objects.equals(parent.getPageId(), pageId)) {
                throw new ServiceException("回复的父批注不存在", 404);
            }
        }
        LocalDateTime now = LocalDateTime.now();
        OaKbPageComment comment = new OaKbPageComment();
        comment.setTenantId(user.getTenantId());
        comment.setPageId(pageId);
        comment.setParentCommentId(parentCommentId);
        comment.setBlockId(dto.getBlockId() != null ? dto.getBlockId().trim() : "");
        comment.setQuoteText(dto.getQuoteText() != null ? dto.getQuoteText().trim() : "");
        comment.setContent(dto.getContent().trim());
        comment.setMentionUserIds(mandatoryReadService.serializeIdList(dto.getMentionUserIds()));
        comment.setResolvedFlag(0);
        comment.setAuthorId(user.getUserId());
        comment.setAuthorName(user.getUserName());
        comment.setDeleted(0);
        comment.setVersion(0);
        comment.setCreateBy(user.getUserName());
        comment.setCreateTime(now);
        comment.setUpdateBy(user.getUserName());
        comment.setUpdateTime(now);
        pageCommentMapper.insert(comment);

        if (dto.getMentionUserIds() != null && !dto.getMentionUserIds().isEmpty()) {
            sendCommentMentionNotices(user, page, comment, dto.getMentionUserIds());
        }
        return toCommentVO(comment);
    }

    @Transactional(rollbackFor = Exception.class)
    public KbPageCommentVO resolveComment(Long pageId, Long commentId, boolean resolved) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbPage page = requirePage(user.getTenantId(), pageId);
        OaKbSpace space = requireSpace(user.getTenantId(), page.getSpaceId());
        KbRoleLevel role = evaluateSinglePageRole(user, space, page);
        if (!permissionEvaluator.canComment(role)) {
            throw new ServiceException("当前权限不足，无法变更批注状态", 403);
        }
        OaKbPageComment comment = pageCommentMapper.selectByIdAndTenant(user.getTenantId(), commentId);
        if (comment == null || !Objects.equals(comment.getPageId(), pageId)) {
            throw new ServiceException("批注不存在", 404);
        }
        LocalDateTime now = LocalDateTime.now();
        int flag = resolved ? 1 : 0;
        pageCommentMapper.updateResolvedStatus(
                user.getTenantId(),
                commentId,
                flag,
                resolved ? user.getUserId() : null,
                resolved ? now : null,
                user.getUserName(),
                now
        );
        OaKbPageComment reloaded = pageCommentMapper.selectByIdAndTenant(user.getTenantId(), commentId);
        return toCommentVO(reloaded != null ? reloaded : comment);
    }

    @Audit(name = "删除知识文档批注", spel = "#commentId", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteComment(Long pageId, Long commentId) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbPage page = requirePage(user.getTenantId(), pageId);
        OaKbSpace space = requireSpace(user.getTenantId(), page.getSpaceId());
        KbRoleLevel role = evaluateSinglePageRole(user, space, page);
        OaKbPageComment comment = pageCommentMapper.selectByIdAndTenant(user.getTenantId(), commentId);
        if (comment == null || !Objects.equals(comment.getPageId(), pageId)) {
            throw new ServiceException("批注不存在", 404);
        }
        boolean isAuthor = Objects.equals(comment.getAuthorId(), user.getUserId());
        if (!isAuthor && !permissionEvaluator.canAdmin(role)) {
            throw new ServiceException("仅批注作者或管理员可删除批注", 403);
        }
        pageCommentMapper.softDeleteComment(user.getTenantId(), commentId, user.getUserName(), LocalDateTime.now());
    }

    // ==================== 强制必读签收与催办 ====================

    @Transactional(rollbackFor = Exception.class)
    public KbReadReceiptVO acknowledgeMandatoryRead(Long pageId) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbPage page = requirePage(user.getTenantId(), pageId);
        OaKbSpace space = requireSpace(user.getTenantId(), page.getSpaceId());
        KbRoleLevel role = evaluateSinglePageRole(user, space, page);
        if (!permissionEvaluator.canRead(role)) {
            throw new ServiceException("无权访问该文档，无法签收", 403);
        }
        return mandatoryReadService.acknowledge(user, page);
    }

    public KbMandatoryStatsVO getMandatoryStats(Long pageId) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbPage page = requirePage(user.getTenantId(), pageId);
        OaKbSpace space = requireSpace(user.getTenantId(), page.getSpaceId());
        KbRoleLevel role = evaluateSinglePageRole(user, space, page);
        if (!permissionEvaluator.canRead(role)) {
            throw new ServiceException("无权查看该文档必读签收统计", 403);
        }
        return mandatoryReadService.buildStats(user.getTenantId(), page);
    }

    @Transactional(rollbackFor = Exception.class)
    public KbRemindResultVO remindMandatoryUnread(Long pageId, KbMandatoryRemindDTO dto) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        OaKbPage page = requirePage(user.getTenantId(), pageId);
        OaKbSpace space = requireSpace(user.getTenantId(), page.getSpaceId());
        KbRoleLevel role = evaluateSinglePageRole(user, space, page);
        if (!permissionEvaluator.canEdit(role)) {
            throw new ServiceException("仅文档编辑者或管理员可发起未读催办", 403);
        }
        return mandatoryReadService.remindUnreadUsers(user, page, dto);
    }

    public List<KbMandatoryTodoVO> listMyMandatoryTodos(Long spaceId) {
        KbUserPrincipal user = KbUserPrincipal.fromCurrentContext();
        List<KbMandatoryTodoVO> rawTodos = readReceiptMapper.selectMyPendingReceipts(
                user.getTenantId(), user.getUserId(), spaceId);
        if (rawTodos == null || rawTodos.isEmpty()) {
            return Collections.emptyList();
        }
        List<KbMandatoryTodoVO> filtered = new ArrayList<>();
        for (KbMandatoryTodoVO todo : rawTodos) {
            OaKbPage page = pageMapper.selectByIdAndTenant(user.getTenantId(), todo.getPageId());
            if (page == null) {
                continue;
            }
            OaKbSpace space = spaceMapper.selectByIdAndTenant(user.getTenantId(), page.getSpaceId());
            if (space == null) {
                continue;
            }
            KbRoleLevel role = evaluateSinglePageRole(user, space, page);
            if (permissionEvaluator.canRead(role)) {
                filtered.add(todo);
            }
        }
        return filtered;
    }

    // ==================== CRM 内部话术检索 ====================

    public List<KbSnippetVO> searchCrmSnippets(Long tenantId, String keyword, Integer limit) {
        Long resolvedTenantId = tenantId;
        if (resolvedTenantId == null) {
            resolvedTenantId = TenantContext.getTenantId();
        }
        if (resolvedTenantId == null) {
            resolvedTenantId = UserContext.getTenantId();
        }
        if (resolvedTenantId == null) {
            throw new ServiceException("租户ID缺失，无法检索客服话术", 400);
        }
        int safeLimit = limit == null ? 10 : Math.max(1, Math.min(limit, 50));
        String trimmedKeyword = StringUtils.hasText(keyword) ? keyword.trim() : null;
        List<KbSnippetVO> items = pageMapper.selectCrmSnippets(resolvedTenantId, trimmedKeyword, safeLimit);
        if (items == null || items.isEmpty()) {
            return Collections.emptyList();
        }
        for (KbSnippetVO item : items) {
            item.setSnippet(htmlSanitizer.buildSnippet(item.getContentPlain(), item.getSummary(), trimmedKeyword, 180));
        }
        return items;
    }

    // ==================== 内部辅助方法 ====================

    private KbPageDetailVO assemblePageDetail(KbUserPrincipal user, OaKbSpace space, OaKbPage page, KbRoleLevel role) {
        KbPageDetailVO detail = new KbPageDetailVO();
        detail.setPageId(page.getPageId());
        detail.setSpaceId(page.getSpaceId());
        detail.setSpaceName(space.getSpaceName());
        detail.setParentPageId(page.getParentPageId());
        detail.setTreePath(page.getTreePath());
        detail.setLegacyDocId(page.getLegacyDocId());
        detail.setTitle(page.getTitle());
        detail.setSummary(page.getSummary());
        detail.setContentJson(page.getContentJson());
        detail.setContentHtml(page.getContentHtml());
        detail.setContentPlain(page.getContentPlain());
        detail.setPermissionMode(page.getPermissionMode());
        detail.setEffectiveRole(role.name());
        detail.setMandatoryReadFlag(page.getMandatoryReadFlag());
        detail.setMandatoryScopeType(page.getMandatoryScopeType());
        detail.setMandatoryScopeIds(mandatoryReadService.parseIdList(page.getMandatoryScopeIds()));
        detail.setReadDeadline(page.getReadDeadline());
        detail.setCrmSnippetFlag(page.getCrmSnippetFlag());
        detail.setExternalVisibleFlag(page.getExternalVisibleFlag());
        detail.setStatus(page.getStatus());
        detail.setSortNo(page.getSortNo());
        detail.setCurrentVersionNo(page.getCurrentVersionNo());
        detail.setAuthorId(page.getAuthorId());
        detail.setAuthorName(page.getAuthorName());
        detail.setPublishTime(page.getPublishTime());
        detail.setVersion(page.getVersion());
        detail.setCreateTime(page.getCreateTime());
        detail.setUpdateTime(page.getUpdateTime());

        detail.setEditLock(editLockService.getLockStatus(user.getTenantId(), page.getPageId(), user.getUserId()));
        int versionNo = page.getCurrentVersionNo() != null ? page.getCurrentVersionNo() : 1;
        OaKbReadReceipt myReceipt = readReceiptMapper.selectByPageVersionAndUser(
                user.getTenantId(), page.getPageId(), versionNo, user.getUserId());
        detail.setMyReceipt(mandatoryReadService.toReceiptVO(myReceipt));

        List<KbPageLinkVO> outbound = linkExtractorService.listVisibleOutboundLinks(user, page.getPageId());
        List<KbPageLinkVO> backlinks = linkExtractorService.listVisibleBacklinks(user, page.getPageId());
        detail.setOutboundLinks(outbound);
        detail.setBacklinks(backlinks);

        List<KbPageCommentVO> comments = buildCommentTree(pageCommentMapper.selectByPageId(user.getTenantId(), page.getPageId()));
        detail.setComments(comments);
        int unresolved = 0;
        for (KbPageCommentVO root : comments) {
            if (!Integer.valueOf(1).equals(root.getResolvedFlag())) {
                unresolved++;
            }
        }
        detail.setUnresolvedCommentCount(unresolved);
        return detail;
    }

    private KbRoleLevel evaluateSinglePageRole(KbUserPrincipal user, OaKbSpace space, OaKbPage page) {
        List<OaKbSpaceMember> members = spaceMemberMapper.selectBySpaceId(user.getTenantId(), space.getSpaceId());
        List<OaKbPage> spacePages = pageMapper.selectBySpaceId(user.getTenantId(), space.getSpaceId());
        Map<Long, OaKbPage> pagesById = indexPages(spacePages);
        pagesById.put(page.getPageId(), page);
        Map<Long, List<OaKbPagePermission>> permsByPageId = loadPermissionsByPageIds(user.getTenantId(), spacePages);
        return permissionEvaluator.evaluatePageRole(user, space, members, page, pagesById, permsByPageId);
    }

    private boolean hasAnyReadablePageInSpace(KbUserPrincipal user, OaKbSpace space, List<OaKbSpaceMember> members) {
        List<OaKbPage> pages = pageMapper.selectBySpaceId(user.getTenantId(), space.getSpaceId());
        if (pages == null || pages.isEmpty()) {
            return false;
        }
        Map<Long, OaKbPage> pagesById = indexPages(pages);
        Map<Long, List<OaKbPagePermission>> permsByPageId = loadPermissionsByPageIds(user.getTenantId(), pages);
        for (OaKbPage page : pages) {
            if (permissionEvaluator.canRead(
                    permissionEvaluator.evaluatePageRole(user, space, members, page, pagesById, permsByPageId))) {
                return true;
            }
        }
        return false;
    }

    private void applyMandatoryConfig(OaKbPage page,
                                      Integer mandatoryReadFlag,
                                      String mandatoryScopeType,
                                      List<Long> mandatoryScopeIds,
                                      LocalDateTime readDeadline) {
        int flag = Integer.valueOf(1).equals(mandatoryReadFlag) ? 1 : 0;
        page.setMandatoryReadFlag(flag);
        if (flag == 1) {
            String scope = StringUtils.hasText(mandatoryScopeType)
                    ? mandatoryScopeType.trim().toUpperCase(Locale.ROOT)
                    : "ALL";
            if (!VALID_MANDATORY_SCOPES.contains(scope)) {
                throw new ServiceException("必读范围只能为 ALL、DEPT 或 USER", 400);
            }
            if (!"ALL".equals(scope) && (mandatoryScopeIds == null || mandatoryScopeIds.isEmpty())) {
                throw new ServiceException("定向必读范围必须选择至少一个部门或人员", 400);
            }
            page.setMandatoryScopeType(scope);
            page.setMandatoryScopeIds("ALL".equals(scope) ? null : mandatoryReadService.serializeIdList(mandatoryScopeIds));
            page.setReadDeadline(readDeadline);
        } else {
            page.setMandatoryScopeType(null);
            page.setMandatoryScopeIds(null);
            page.setReadDeadline(null);
        }
    }

    private List<KbPageCommentVO> buildCommentTree(List<OaKbPageComment> rows) {
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, KbPageCommentVO> voMap = new LinkedHashMap<>();
        for (OaKbPageComment row : rows) {
            voMap.put(row.getCommentId(), toCommentVO(row));
        }
        List<KbPageCommentVO> roots = new ArrayList<>();
        for (KbPageCommentVO vo : voMap.values()) {
            Long parentId = vo.getParentCommentId();
            if (parentId != null && parentId > 0L && voMap.containsKey(parentId)) {
                voMap.get(parentId).getReplies().add(vo);
            } else {
                roots.add(vo);
            }
        }
        return roots;
    }

    private KbPageCommentVO toCommentVO(OaKbPageComment row) {
        KbPageCommentVO vo = new KbPageCommentVO();
        vo.setCommentId(row.getCommentId());
        vo.setPageId(row.getPageId());
        vo.setParentCommentId(row.getParentCommentId());
        vo.setBlockId(row.getBlockId());
        vo.setQuoteText(row.getQuoteText());
        vo.setContent(row.getContent());
        vo.setMentionUserIds(mandatoryReadService.parseIdList(row.getMentionUserIds()));
        vo.setResolvedFlag(row.getResolvedFlag());
        vo.setResolvedBy(row.getResolvedBy());
        vo.setResolvedTime(row.getResolvedTime());
        vo.setAuthorId(row.getAuthorId());
        vo.setAuthorName(row.getAuthorName());
        vo.setCreateTime(row.getCreateTime());
        return vo;
    }

    private void sendCommentMentionNotices(KbUserPrincipal operator,
                                           OaKbPage page,
                                           OaKbPageComment comment,
                                           List<Long> mentionUserIds) {
        if (messageSender == null) {
            return;
        }
        Set<Long> uniqueIds = new LinkedHashSet<>();
        for (Long uid : mentionUserIds) {
            if (uid != null && !Objects.equals(uid, operator.getUserId())) {
                uniqueIds.add(uid);
            }
        }
        for (Long targetUserId : uniqueIds) {
            try {
                MessageSendRequest req = MessageSendRequest.legacy(
                        targetUserId,
                        "知识文档批注 @ 提及通知",
                        operator.getUserName() + " 在文档《" + page.getTitle() + "》的批注中提及了您：" + comment.getContent(),
                        "2",
                        operator.getUserId(),
                        operator.getUserName()
                );
                req.setBizType("OA_KB_COMMENT_MENTION");
                req.setBizId(String.valueOf(comment.getCommentId()));
                req.setLinkUrl("/oa/knowledge?spaceId=" + page.getSpaceId() + "&pageId=" + page.getPageId());
                req.setDeduplicationKey(operator.getTenantId() + ":OA_KB_COMMENT:" + comment.getCommentId() + ":" + targetUserId);
                messageSender.send(req);
            } catch (RuntimeException ex) {
                log.warn("发送批注 @ 提及通知失败，已忽略: commentId={}, targetUserId={}, err={}",
                        comment.getCommentId(), targetUserId, ex.getMessage());
            }
        }
    }

    private List<KbPermissionEntryDTO> sanitizePermissionEntries(List<KbPermissionEntryDTO> rawEntries) {
        if (rawEntries == null || rawEntries.isEmpty()) {
            return Collections.emptyList();
        }
        Map<String, KbPermissionEntryDTO> deduplicated = new LinkedHashMap<>();
        for (KbPermissionEntryDTO item : rawEntries) {
            if (item == null || item.getSubjectId() == null || !StringUtils.hasText(item.getSubjectType())) {
                continue;
            }
            String subjectType = item.getSubjectType().trim().toUpperCase(Locale.ROOT);
            if (!VALID_SUBJECT_TYPES.contains(subjectType)) {
                throw new ServiceException("不支持的授权主体类型: " + item.getSubjectType(), 400);
            }
            KbRoleLevel level = KbRoleLevel.fromCode(item.getRoleLevel());
            KbPermissionEntryDTO clean = new KbPermissionEntryDTO();
            clean.setSubjectType(subjectType);
            clean.setSubjectId(item.getSubjectId());
            clean.setSubjectName(item.getSubjectName() != null ? item.getSubjectName().trim() : "");
            clean.setRoleLevel(level.name());
            deduplicated.put(subjectType + ":" + item.getSubjectId(), clean);
        }
        return new ArrayList<>(deduplicated.values());
    }

    private OaKbSpace requireSpace(Long tenantId, Long spaceId) {
        OaKbSpace space = spaceMapper.selectByIdAndTenant(tenantId, spaceId);
        if (space == null) {
            throw new ServiceException("知识空间不存在", 404);
        }
        return space;
    }

    private OaKbPage requirePage(Long tenantId, Long pageId) {
        OaKbPage page = pageMapper.selectByIdAndTenant(tenantId, pageId);
        if (page == null) {
            throw new ServiceException("知识页面不存在", 404);
        }
        return page;
    }

    private Map<Long, OaKbPage> indexPages(List<OaKbPage> pages) {
        Map<Long, OaKbPage> map = new HashMap<>();
        if (pages != null) {
            for (OaKbPage page : pages) {
                if (page != null && page.getPageId() != null) {
                    map.put(page.getPageId(), page);
                }
            }
        }
        return map;
    }

    private Map<Long, List<OaKbPagePermission>> loadPermissionsByPageIds(Long tenantId, List<OaKbPage> pages) {
        if (pages == null || pages.isEmpty()) {
            return Collections.emptyMap();
        }
        Set<Long> ids = new LinkedHashSet<>();
        for (OaKbPage page : pages) {
            if (page != null && page.getPageId() != null) {
                ids.add(page.getPageId());
            }
        }
        return loadPermissionsByIdSet(tenantId, ids);
    }

    private Map<Long, List<OaKbPagePermission>> loadPermissionsByIdSet(Long tenantId, Set<Long> pageIds) {
        if (pageIds == null || pageIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<OaKbPagePermission> rows = pagePermissionMapper.selectByPageIds(tenantId, new ArrayList<>(pageIds));
        Map<Long, List<OaKbPagePermission>> grouped = new HashMap<>();
        if (rows != null) {
            for (OaKbPagePermission row : rows) {
                grouped.computeIfAbsent(row.getPageId(), key -> new ArrayList<>()).add(row);
            }
        }
        return grouped;
    }

    private Map<Long, String> loadMyAckStatus(KbUserPrincipal user, List<OaKbPage> visiblePages) {
        if (visiblePages.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> ids = visiblePages.stream().map(OaKbPage::getPageId).toList();
        List<OaKbReadReceipt> receipts = readReceiptMapper.selectMyReceiptsByPageIds(user.getTenantId(), user.getUserId(), ids);
        Map<Long, Integer> currentVerByPageId = new HashMap<>();
        for (OaKbPage page : visiblePages) {
            currentVerByPageId.put(page.getPageId(), page.getCurrentVersionNo() != null ? page.getCurrentVersionNo() : 1);
        }
        Map<Long, String> statusMap = new HashMap<>();
        if (receipts != null) {
            for (OaKbReadReceipt receipt : receipts) {
                Integer currentVer = currentVerByPageId.get(receipt.getPageId());
                if (Objects.equals(currentVer, receipt.getPageVersionNo())) {
                    statusMap.put(receipt.getPageId(), receipt.getAckStatus());
                }
            }
        }
        return statusMap;
    }

    private void sortTreeNodes(List<KbPageTreeNodeVO> nodes) {
        nodes.sort(Comparator.comparing(
                        (KbPageTreeNodeVO node) -> node.getSortNo() != null ? node.getSortNo() : 0)
                .thenComparing(KbPageTreeNodeVO::getPageId));
        for (KbPageTreeNodeVO node : nodes) {
            if (node.getChildren() != null && !node.getChildren().isEmpty()) {
                sortTreeNodes(node.getChildren());
            }
        }
    }

    private Map<Long, List<OaKbSpaceMember>> groupSpaceMembers(List<OaKbSpaceMember> rows) {
        Map<Long, List<OaKbSpaceMember>> grouped = new HashMap<>();
        if (rows != null) {
            for (OaKbSpaceMember row : rows) {
                grouped.computeIfAbsent(row.getSpaceId(), key -> new ArrayList<>()).add(row);
            }
        }
        return grouped;
    }

    private Map<Long, Integer> toCountMap(List<KbSpaceCountVO> rows) {
        Map<Long, Integer> map = new HashMap<>();
        if (rows != null) {
            for (KbSpaceCountVO row : rows) {
                if (row != null && row.getSpaceId() != null) {
                    map.put(row.getSpaceId(), row.getTotalCount() != null ? row.getTotalCount() : 0);
                }
            }
        }
        return map;
    }

    private String normalizeSpaceKey(String rawKey) {
        String key = rawKey == null ? "" : rawKey.trim().toLowerCase(Locale.ROOT);
        if (!key.matches("^[a-z0-9][a-z0-9_-]{1,63}$")) {
            throw new ServiceException("空间标识键须为2~64位小写字母、数字、下划线或短横线", 400);
        }
        return key;
    }

    private String normalizeTreePath(String path) {
        if (!StringUtils.hasText(path)) {
            return "/";
        }
        String normalized = path.trim();
        if (!normalized.startsWith("/")) {
            normalized = "/" + normalized;
        }
        if (!normalized.endsWith("/")) {
            normalized = normalized + "/";
        }
        return normalized;
    }

    private KbSpaceVO toSpaceVO(OaKbSpace space, KbRoleLevel role, int pageCount, int pendingMandatoryCount) {
        KbSpaceVO vo = new KbSpaceVO();
        vo.setSpaceId(space.getSpaceId());
        vo.setSpaceKey(space.getSpaceKey());
        vo.setSpaceName(space.getSpaceName());
        vo.setIcon(space.getIcon());
        vo.setDescription(space.getDescription());
        vo.setVisibilityMode(space.getVisibilityMode());
        vo.setOwnerId(space.getOwnerId());
        vo.setOwnerName(space.getOwnerName());
        vo.setSortNo(space.getSortNo());
        vo.setStatus(space.getStatus());
        vo.setEffectiveRole(role != null ? role.name() : KbRoleLevel.NO_ACCESS.name());
        vo.setPageCount(pageCount);
        vo.setPendingMandatoryCount(pendingMandatoryCount);
        vo.setVersion(space.getVersion());
        vo.setCreateTime(space.getCreateTime());
        vo.setUpdateTime(space.getUpdateTime());
        return vo;
    }

    private KbPermissionEntryVO toSpaceMemberVO(OaKbSpaceMember row) {
        KbPermissionEntryVO vo = new KbPermissionEntryVO();
        vo.setId(row.getId());
        vo.setSubjectType(row.getSubjectType());
        vo.setSubjectId(row.getSubjectId());
        vo.setSubjectName(row.getSubjectName());
        vo.setRoleLevel(row.getRoleLevel());
        vo.setUpdateTime(row.getUpdateTime());
        return vo;
    }

    private KbPermissionEntryVO toPagePermVO(OaKbPagePermission row) {
        KbPermissionEntryVO vo = new KbPermissionEntryVO();
        vo.setId(row.getId());
        vo.setSubjectType(row.getSubjectType());
        vo.setSubjectId(row.getSubjectId());
        vo.setSubjectName(row.getSubjectName());
        vo.setRoleLevel(row.getRoleLevel());
        vo.setUpdateTime(row.getUpdateTime());
        return vo;
    }
}
