package com.cloudflow.oa.kb;

import com.cloudflow.oa.kb.entity.OaKbPage;
import com.cloudflow.oa.kb.entity.OaKbPagePermission;
import com.cloudflow.oa.kb.entity.OaKbSpace;
import com.cloudflow.oa.kb.entity.OaKbSpaceMember;
import com.cloudflow.oa.kb.enums.KbRoleLevel;
import com.cloudflow.oa.kb.service.KbPermissionEvaluator;
import com.cloudflow.oa.kb.service.KbUserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 空间/页面权限继承覆写与 NO_ACCESS 拒绝优先单元测试。
 */
class KbPermissionEvaluatorTest {

    private KbPermissionEvaluator evaluator;

    @BeforeEach
    void setUp() {
        evaluator = new KbPermissionEvaluator();
    }

    @Test
    void privateSpaceGrantsExplicitMembersAndDeniesOthers() {
        OaKbSpace space = buildSpace(1L, "PRIVATE", 100L);
        List<OaKbSpaceMember> members = List.of(
                buildSpaceMember(1L, "USER", 201L, "alice", "EDITOR"),
                buildSpaceMember(1L, "DEPT", 10L, "研发部", "VIEWER"),
                buildSpaceMember(1L, "ROLE", 2L, "kb_reviewer", "COMMENTER")
        );

        KbUserPrincipal owner = new KbUserPrincipal(100000L, 100L, "owner", 1L, "管理部", Set.of("admin"));
        KbUserPrincipal alice = new KbUserPrincipal(100000L, 201L, "alice", 20L, "产品部", Set.of());
        KbUserPrincipal bob = new KbUserPrincipal(100000L, 202L, "bob", 10L, "研发部", Set.of("kb_reviewer"));
        KbUserPrincipal outsider = new KbUserPrincipal(100000L, 203L, "outsider", 30L, "财务部", Set.of());

        assertEquals(KbRoleLevel.ADMIN, evaluator.evaluateSpaceRole(owner, space, members));
        assertEquals(KbRoleLevel.EDITOR, evaluator.evaluateSpaceRole(alice, space, members));
        // 多主体命中（部门 VIEWER + 角色 COMMENTER）取高权限 COMMENTER
        assertEquals(KbRoleLevel.COMMENTER, evaluator.evaluateSpaceRole(bob, space, members));
        assertEquals(KbRoleLevel.NO_ACCESS, evaluator.evaluateSpaceRole(outsider, space, members));
    }

    @Test
    void explicitNoAccessOverridesTenantEditAndDeptGrant() {
        OaKbSpace space = buildSpace(2L, "TENANT_EDIT", 100L);
        List<OaKbSpaceMember> members = List.of(
                buildSpaceMember(2L, "DEPT", 10L, "研发部", "ADMIN"),
                buildSpaceMember(2L, "USER", 202L, "bob", "NO_ACCESS")
        );

        KbUserPrincipal bob = new KbUserPrincipal(100000L, 202L, "bob", 10L, "研发部", Set.of());
        KbUserPrincipal normalUser = new KbUserPrincipal(100000L, 205L, "charlie", 99L, "市场部", Set.of());

        assertEquals(KbRoleLevel.NO_ACCESS, evaluator.evaluateSpaceRole(bob, space, members));
        assertFalse(evaluator.canRead(evaluator.evaluateSpaceRole(bob, space, members)));
        assertEquals(KbRoleLevel.EDITOR, evaluator.evaluateSpaceRole(normalUser, space, members));
        assertTrue(evaluator.canEdit(evaluator.evaluateSpaceRole(normalUser, space, members)));
    }

    @Test
    void customPageRestrictsAccessAndChildInheritsNearestCustomAncestor() {
        OaKbSpace space = buildSpace(3L, "PRIVATE", 100L);
        List<OaKbSpaceMember> members = List.of(
                buildSpaceMember(3L, "USER", 201L, "userA", "EDITOR"),
                buildSpaceMember(3L, "USER", 202L, "userB", "EDITOR")
        );

        OaKbPage rootPage = buildPage(10L, 3L, 0L, "/10/", "INHERIT");
        OaKbPage customPage = buildPage(11L, 3L, 10L, "/10/11/", "CUSTOM");
        OaKbPage grandChildPage = buildPage(12L, 3L, 11L, "/10/11/12/", "INHERIT");

        Map<Long, OaKbPage> pagesById = new HashMap<>();
        pagesById.put(rootPage.getPageId(), rootPage);
        pagesById.put(customPage.getPageId(), customPage);
        pagesById.put(grandChildPage.getPageId(), grandChildPage);

        Map<Long, List<OaKbPagePermission>> permsByPageId = new HashMap<>();
        permsByPageId.put(customPage.getPageId(), List.of(
                buildPagePerm(11L, "USER", 201L, "userA", "VIEWER")
        ));

        KbUserPrincipal userA = new KbUserPrincipal(100000L, 201L, "userA", 10L, "产品部", Set.of());
        KbUserPrincipal userB = new KbUserPrincipal(100000L, 202L, "userB", 10L, "产品部", Set.of());

        // 根页 INHERIT：A、B 均为空间 EDITOR
        assertEquals(KbRoleLevel.EDITOR,
                evaluator.evaluatePageRole(userA, space, members, rootPage, pagesById, permsByPageId));
        assertEquals(KbRoleLevel.EDITOR,
                evaluator.evaluatePageRole(userB, space, members, rootPage, pagesById, permsByPageId));

        // CUSTOM 仅 A 可见：A 降为 VIEWER，B 彻底无权（NO_ACCESS）
        assertEquals(KbRoleLevel.VIEWER,
                evaluator.evaluatePageRole(userA, space, members, customPage, pagesById, permsByPageId));
        assertEquals(KbRoleLevel.NO_ACCESS,
                evaluator.evaluatePageRole(userB, space, members, customPage, pagesById, permsByPageId));

        // 孙页 INHERIT 继承最近 CUSTOM 父页：A 为 VIEWER，B 仍为 NO_ACCESS
        assertEquals(KbRoleLevel.VIEWER,
                evaluator.evaluatePageRole(userA, space, members, grandChildPage, pagesById, permsByPageId));
        assertEquals(KbRoleLevel.NO_ACCESS,
                evaluator.evaluatePageRole(userB, space, members, grandChildPage, pagesById, permsByPageId));
    }

    @Test
    void pageLevelExplicitNoAccessBeatsDeptAllowRule() {
        OaKbSpace space = buildSpace(4L, "TENANT_READ", 100L);
        OaKbPage customPage = buildPage(20L, 4L, 0L, "/20/", "CUSTOM");
        Map<Long, OaKbPage> pagesById = Map.of(20L, customPage);
        Map<Long, List<OaKbPagePermission>> permsByPageId = Map.of(
                20L,
                List.of(
                        buildPagePerm(20L, "DEPT", 10L, "法务部", "EDITOR"),
                        buildPagePerm(20L, "USER", 301L, "deniedUser", "NO_ACCESS")
                )
        );

        KbUserPrincipal deniedUser = new KbUserPrincipal(100000L, 301L, "deniedUser", 10L, "法务部", Set.of());
        KbUserPrincipal peerUser = new KbUserPrincipal(100000L, 302L, "peerUser", 10L, "法务部", Set.of());

        assertEquals(KbRoleLevel.NO_ACCESS,
                evaluator.evaluatePageRole(deniedUser, space, Collections.emptyList(), customPage, pagesById, permsByPageId));
        assertEquals(KbRoleLevel.EDITOR,
                evaluator.evaluatePageRole(peerUser, space, Collections.emptyList(), customPage, pagesById, permsByPageId));
    }

    private OaKbSpace buildSpace(Long spaceId, String visibilityMode, Long ownerId) {
        OaKbSpace space = new OaKbSpace();
        space.setSpaceId(spaceId);
        space.setTenantId(100000L);
        space.setVisibilityMode(visibilityMode);
        space.setOwnerId(ownerId);
        return space;
    }

    private OaKbSpaceMember buildSpaceMember(Long spaceId, String subjectType, Long subjectId, String subjectName, String roleLevel) {
        OaKbSpaceMember member = new OaKbSpaceMember();
        member.setSpaceId(spaceId);
        member.setSubjectType(subjectType);
        member.setSubjectId(subjectId);
        member.setSubjectName(subjectName);
        member.setRoleLevel(roleLevel);
        return member;
    }

    private OaKbPage buildPage(Long pageId, Long spaceId, Long parentPageId, String treePath, String permissionMode) {
        OaKbPage page = new OaKbPage();
        page.setPageId(pageId);
        page.setTenantId(100000L);
        page.setSpaceId(spaceId);
        page.setParentPageId(parentPageId);
        page.setTreePath(treePath);
        page.setPermissionMode(permissionMode);
        return page;
    }

    private OaKbPagePermission buildPagePerm(Long pageId, String subjectType, Long subjectId, String subjectName, String roleLevel) {
        OaKbPagePermission perm = new OaKbPagePermission();
        perm.setPageId(pageId);
        perm.setSubjectType(subjectType);
        perm.setSubjectId(subjectId);
        perm.setSubjectName(subjectName);
        perm.setRoleLevel(roleLevel);
        return perm;
    }
}
