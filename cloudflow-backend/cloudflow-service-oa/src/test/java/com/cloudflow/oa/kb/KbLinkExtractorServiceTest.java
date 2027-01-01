package com.cloudflow.oa.kb;

import com.cloudflow.oa.kb.dto.KbPageLinkTargetDTO;
import com.cloudflow.oa.kb.entity.OaKbPage;
import com.cloudflow.oa.kb.entity.OaKbPageLink;
import com.cloudflow.oa.kb.entity.OaKbPagePermission;
import com.cloudflow.oa.kb.entity.OaKbSpace;
import com.cloudflow.oa.kb.entity.OaKbSpaceMember;
import com.cloudflow.oa.kb.mapper.OaKbPageLinkMapper;
import com.cloudflow.oa.kb.mapper.OaKbPageMapper;
import com.cloudflow.oa.kb.mapper.OaKbPagePermissionMapper;
import com.cloudflow.oa.kb.mapper.OaKbSpaceMapper;
import com.cloudflow.oa.kb.mapper.OaKbSpaceMemberMapper;
import com.cloudflow.oa.kb.service.KbLinkExtractorService;
import com.cloudflow.oa.kb.service.KbPermissionEvaluator;
import com.cloudflow.oa.kb.service.KbUserPrincipal;
import com.cloudflow.oa.kb.vo.KbPageLinkVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 双向链接提取、原子刷新与反向链接无权源文档过滤单元测试。
 */
class KbLinkExtractorServiceTest {

    private OaKbPageLinkMapper pageLinkMapper;
    private OaKbPageMapper pageMapper;
    private OaKbSpaceMapper spaceMapper;
    private OaKbSpaceMemberMapper spaceMemberMapper;
    private OaKbPagePermissionMapper pagePermissionMapper;
    private KbLinkExtractorService service;

    @BeforeEach
    void setUp() {
        pageLinkMapper = mock(OaKbPageLinkMapper.class);
        pageMapper = mock(OaKbPageMapper.class);
        spaceMapper = mock(OaKbSpaceMapper.class);
        spaceMemberMapper = mock(OaKbSpaceMemberMapper.class);
        pagePermissionMapper = mock(OaKbPagePermissionMapper.class);
        KbPermissionEvaluator evaluator = new KbPermissionEvaluator();
        service = new KbLinkExtractorService(
                pageLinkMapper,
                pageMapper,
                spaceMapper,
                spaceMemberMapper,
                pagePermissionMapper,
                evaluator
        );
    }

    @Test
    void extractsWikiAndHtmlLinksAndSkipsSelfReference() {
        KbPageLinkTargetDTO explicit = new KbPageLinkTargetDTO();
        explicit.setTargetPageId(300L);
        explicit.setLinkLabel("报销制度");

        String contentJson = "{\"type\":\"doc\",\"content\":[{\"type\":\"text\",\"text\":\"参考 [[100:自身]] 和 [[200:安全规范]]\"}]}";
        String contentHtml = "<p><a data-kb-page-id=\"400\" href=\"#kb-page-400\">运维手册</a></p>";

        Map<Long, String> extracted = service.extractLinkTargets(100L, contentJson, contentHtml, "", List.of(explicit));

        assertEquals(3, extracted.size());
        assertFalse(extracted.containsKey(100L));
        assertEquals("安全规范", extracted.get(200L));
        assertEquals("报销制度", extracted.get(300L));
        assertTrue(extracted.containsKey(400L));
    }

    @Test
    void refreshLinksAtomicallyReplacesExistingLinks() {
        OaKbPage targetPage = new OaKbPage();
        targetPage.setPageId(200L);
        targetPage.setTitle("财务报销规范");

        when(pageMapper.selectByIdsAndTenant(eq(100000L), anyList())).thenReturn(List.of(targetPage));

        List<OaKbPageLink> inserted = service.refreshLinks(
                100000L,
                100L,
                null,
                "<p>见 [[200:财务报销规范]] 与 [[999:不存在文档]]</p>",
                null,
                Collections.emptyList(),
                "alice"
        );

        verify(pageLinkMapper).deleteBySourcePageId(100000L, 100L);
        verify(pageLinkMapper).batchInsert(anyList());
        assertEquals(1, inserted.size());
        assertEquals(200L, inserted.get(0).getTargetPageId());
        assertEquals("财务报销规范", inserted.get(0).getLinkLabel());
    }

    @Test
    void backlinksStrictlyFilterOutUnauthorizedSourcePages() {
        // 空间 1 为私有空间；页面 A(101) 为 CUSTOM 仅用户 A(201) 可见；页面 B(102) 为 INHERIT 全空间成员可见
        // 页面 A 和 B 均引用了公开文档 C(200)
        OaKbPageLink linkFromA = new OaKbPageLink();
        linkFromA.setSourcePageId(101L);
        linkFromA.setTargetPageId(200L);
        linkFromA.setLinkLabel("文档C");

        OaKbPageLink linkFromB = new OaKbPageLink();
        linkFromB.setSourcePageId(102L);
        linkFromB.setTargetPageId(200L);
        linkFromB.setLinkLabel("文档C");

        OaKbSpace privateSpace = new OaKbSpace();
        privateSpace.setSpaceId(1L);
        privateSpace.setSpaceName("私有空间");
        privateSpace.setVisibilityMode("PRIVATE");
        privateSpace.setOwnerId(100L);

        OaKbSpaceMember memberA = new OaKbSpaceMember();
        memberA.setSpaceId(1L);
        memberA.setSubjectType("USER");
        memberA.setSubjectId(201L);
        memberA.setRoleLevel("EDITOR");

        OaKbSpaceMember memberB = new OaKbSpaceMember();
        memberB.setSpaceId(1L);
        memberB.setSubjectType("USER");
        memberB.setSubjectId(202L);
        memberB.setRoleLevel("VIEWER");

        OaKbPage pageA = new OaKbPage();
        pageA.setPageId(101L);
        pageA.setSpaceId(1L);
        pageA.setParentPageId(0L);
        pageA.setTitle("机密文档A");
        pageA.setPermissionMode("CUSTOM");
        pageA.setStatus("PUBLISHED");

        OaKbPage pageB = new OaKbPage();
        pageB.setPageId(102L);
        pageB.setSpaceId(1L);
        pageB.setParentPageId(0L);
        pageB.setTitle("常规文档B");
        pageB.setPermissionMode("INHERIT");
        pageB.setStatus("PUBLISHED");

        OaKbPagePermission onlyUserA = new OaKbPagePermission();
        onlyUserA.setPageId(101L);
        onlyUserA.setSubjectType("USER");
        onlyUserA.setSubjectId(201L);
        onlyUserA.setRoleLevel("EDITOR");

        when(pageLinkMapper.selectBacklinks(100000L, 200L)).thenReturn(List.of(linkFromA, linkFromB));
        when(pageMapper.selectByIdsAndTenant(eq(100000L), anyList())).thenReturn(List.of(pageA, pageB));
        when(spaceMapper.selectByIdAndTenant(100000L, 1L)).thenReturn(privateSpace);
        when(spaceMemberMapper.selectByTenantAndSpaceIds(eq(100000L), anyList())).thenReturn(List.of(memberA, memberB));
        when(pageMapper.selectBySpaceId(100000L, 1L)).thenReturn(List.of(pageA, pageB));
        when(pagePermissionMapper.selectByPageIds(eq(100000L), anyList())).thenReturn(List.of(onlyUserA));

        KbUserPrincipal userA = new KbUserPrincipal(100000L, 201L, "userA", 10L, "研发部", Set.of());
        KbUserPrincipal userB = new KbUserPrincipal(100000L, 202L, "userB", 10L, "研发部", Set.of());

        List<KbPageLinkVO> visibleToA = service.listVisibleBacklinks(userA, 200L);
        List<KbPageLinkVO> visibleToB = service.listVisibleBacklinks(userB, 200L);

        assertEquals(2, visibleToA.size());
        assertEquals(1, visibleToB.size());
        assertEquals(102L, visibleToB.get(0).getPageId());
        assertEquals("常规文档B", visibleToB.get(0).getTitle());
    }
}
