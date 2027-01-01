package com.cloudflow.oa.kb.service;

import com.cloudflow.oa.kb.entity.OaKbPage;
import com.cloudflow.oa.kb.entity.OaKbPagePermission;
import com.cloudflow.oa.kb.entity.OaKbSpace;
import com.cloudflow.oa.kb.entity.OaKbSpaceMember;
import com.cloudflow.oa.kb.enums.KbRoleLevel;
import com.cloudflow.oa.kb.enums.KbVisibilityMode;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 知识空间与页面权限继承/覆写评估引擎。
 * 规则：
 * 1. 角色等级：NO_ACCESS < VIEWER < COMMENTER < EDITOR < ADMIN；
 * 2. 空间可见性：PRIVATE(NO_ACCESS) / TENANT_READ(VIEWER) / TENANT_EDIT(EDITOR)；
 * 3. 页面模式：INHERIT 继承父页面或空间权限，CUSTOM 仅采用本页覆写规则（空间负责人未显式拒绝时保留 ADMIN）；
 * 4. 显式 NO_ACCESS 拒绝优先于任何同级或上级授权，同一主体命中多条非拒绝规则时取最高权限。
 */
@Component
public class KbPermissionEvaluator {

    private static final String MODE_CUSTOM = "CUSTOM";

    public KbRoleLevel evaluateSpaceRole(KbUserPrincipal user,
                                         OaKbSpace space,
                                         List<OaKbSpaceMember> spaceMembers) {
        if (user == null || user.getUserId() == null || space == null) {
            return KbRoleLevel.NO_ACCESS;
        }
        boolean isOwner = space.getOwnerId() != null && space.getOwnerId().equals(user.getUserId());
        KbRoleLevel baseline = KbVisibilityMode.fromCode(space.getVisibilityMode()).getDefaultRoleLevel();
        KbRoleLevel matchedHighest = null;
        if (spaceMembers != null) {
            for (OaKbSpaceMember member : spaceMembers) {
                if (member == null || !matchesSubject(user, member.getSubjectType(), member.getSubjectId(), member.getSubjectName())) {
                    continue;
                }
                KbRoleLevel role = KbRoleLevel.fromCode(member.getRoleLevel());
                if (role == KbRoleLevel.NO_ACCESS) {
                    return KbRoleLevel.NO_ACCESS;
                }
                matchedHighest = KbRoleLevel.higher(matchedHighest, role);
            }
        }
        if (isOwner) {
            return KbRoleLevel.ADMIN;
        }
        return KbRoleLevel.higher(baseline, matchedHighest);
    }

    public KbRoleLevel evaluatePageRole(KbUserPrincipal user,
                                        OaKbSpace space,
                                        List<OaKbSpaceMember> spaceMembers,
                                        OaKbPage targetPage,
                                        Map<Long, OaKbPage> pagesById,
                                        Map<Long, List<OaKbPagePermission>> permissionsByPageId) {
        if (user == null || user.getUserId() == null || space == null || targetPage == null) {
            return KbRoleLevel.NO_ACCESS;
        }
        boolean isSpaceOwner = space.getOwnerId() != null && space.getOwnerId().equals(user.getUserId());
        Set<Long> visited = new HashSet<>();
        OaKbPage current = targetPage;
        while (current != null && current.getPageId() != null && visited.add(current.getPageId())) {
            List<OaKbPagePermission> pagePermissions = permissionsByPageId == null
                    ? Collections.emptyList()
                    : permissionsByPageId.getOrDefault(current.getPageId(), Collections.emptyList());

            KbRoleLevel matchedHighest = null;
            for (OaKbPagePermission perm : pagePermissions) {
                if (perm == null || !matchesSubject(user, perm.getSubjectType(), perm.getSubjectId(), perm.getSubjectName())) {
                    continue;
                }
                KbRoleLevel level = KbRoleLevel.fromCode(perm.getRoleLevel());
                if (level == KbRoleLevel.NO_ACCESS) {
                    return KbRoleLevel.NO_ACCESS;
                }
                matchedHighest = KbRoleLevel.higher(matchedHighest, level);
            }

            if (MODE_CUSTOM.equalsIgnoreCase(current.getPermissionMode())) {
                if (matchedHighest != null) {
                    return matchedHighest;
                }
                return isSpaceOwner ? KbRoleLevel.ADMIN : KbRoleLevel.NO_ACCESS;
            }

            Long parentId = current.getParentPageId();
            if (parentId == null || parentId <= 0L || pagesById == null) {
                break;
            }
            current = pagesById.get(parentId);
        }
        return evaluateSpaceRole(user, space, spaceMembers);
    }

    public boolean canRead(KbRoleLevel level) {
        return level != null && level.atLeast(KbRoleLevel.VIEWER);
    }

    public boolean canComment(KbRoleLevel level) {
        return level != null && level.atLeast(KbRoleLevel.COMMENTER);
    }

    public boolean canEdit(KbRoleLevel level) {
        return level != null && level.atLeast(KbRoleLevel.EDITOR);
    }

    public boolean canAdmin(KbRoleLevel level) {
        return level != null && level.atLeast(KbRoleLevel.ADMIN);
    }

    private boolean matchesSubject(KbUserPrincipal user,
                                   String subjectType,
                                   Long subjectId,
                                   String subjectName) {
        if (!StringUtils.hasText(subjectType) || subjectId == null) {
            return false;
        }
        String normalizedType = subjectType.trim().toUpperCase();
        if ("USER".equals(normalizedType)) {
            return Objects.equals(user.getUserId(), subjectId);
        }
        if ("DEPT".equals(normalizedType)) {
            return user.getDeptId() != null && Objects.equals(user.getDeptId(), subjectId);
        }
        if ("ROLE".equals(normalizedType)) {
            Set<String> roleKeys = user.getRoleKeys();
            if (roleKeys == null || roleKeys.isEmpty()) {
                return false;
            }
            String idText = String.valueOf(subjectId);
            for (String roleKey : roleKeys) {
                if (!StringUtils.hasText(roleKey)) {
                    continue;
                }
                if (idText.equals(roleKey.trim())) {
                    return true;
                }
                if (StringUtils.hasText(subjectName) && roleKey.trim().equalsIgnoreCase(subjectName.trim())) {
                    return true;
                }
            }
        }
        return false;
    }
}
