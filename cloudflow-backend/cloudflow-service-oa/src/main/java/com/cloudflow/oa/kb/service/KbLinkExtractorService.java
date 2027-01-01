package com.cloudflow.oa.kb.service;

import com.cloudflow.oa.kb.dto.KbPageLinkTargetDTO;
import com.cloudflow.oa.kb.entity.OaKbPage;
import com.cloudflow.oa.kb.entity.OaKbPageLink;
import com.cloudflow.oa.kb.entity.OaKbPagePermission;
import com.cloudflow.oa.kb.entity.OaKbSpace;
import com.cloudflow.oa.kb.entity.OaKbSpaceMember;
import com.cloudflow.oa.kb.enums.KbRoleLevel;
import com.cloudflow.oa.kb.mapper.OaKbPageLinkMapper;
import com.cloudflow.oa.kb.mapper.OaKbPageMapper;
import com.cloudflow.oa.kb.mapper.OaKbPagePermissionMapper;
import com.cloudflow.oa.kb.mapper.OaKbSpaceMapper;
import com.cloudflow.oa.kb.mapper.OaKbSpaceMemberMapper;
import com.cloudflow.oa.kb.vo.KbPageLinkVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 知识文档双向链接自动提取、原子刷新与无权过滤服务。
 */
@Service
@RequiredArgsConstructor
public class KbLinkExtractorService {

    private static final Pattern WIKI_LINK_PATTERN = Pattern.compile("\\[\\[(\\d+)(?::([^\\]]+))?\\]\\]");
    private static final Pattern HTML_DATA_LINK_PATTERN = Pattern.compile("data-kb-page-id\\s*=\\s*\"(\\d+)\"");
    private static final Pattern HASH_LINK_PATTERN = Pattern.compile("#kb-page-(\\d+)");

    private final OaKbPageLinkMapper pageLinkMapper;
    private final OaKbPageMapper pageMapper;
    private final OaKbSpaceMapper spaceMapper;
    private final OaKbSpaceMemberMapper spaceMemberMapper;
    private final OaKbPagePermissionMapper pagePermissionMapper;
    private final KbPermissionEvaluator permissionEvaluator;

    public Map<Long, String> extractLinkTargets(Long sourcePageId,
                                                String contentJson,
                                                String contentHtml,
                                                String contentPlain,
                                                List<KbPageLinkTargetDTO> explicitTargets) {
        Map<Long, String> targets = new LinkedHashMap<>();
        if (explicitTargets != null) {
            for (KbPageLinkTargetDTO item : explicitTargets) {
                if (item != null && item.getTargetPageId() != null && !Objects.equals(item.getTargetPageId(), sourcePageId)) {
                    targets.put(item.getTargetPageId(), trimLabel(item.getLinkLabel()));
                }
            }
        }
        collectWikiPatterns(sourcePageId, contentJson, targets);
        collectWikiPatterns(sourcePageId, contentPlain, targets);
        collectWikiPatterns(sourcePageId, contentHtml, targets);
        collectIdPattern(sourcePageId, contentHtml, HTML_DATA_LINK_PATTERN, targets);
        collectIdPattern(sourcePageId, contentHtml, HASH_LINK_PATTERN, targets);
        collectIdPattern(sourcePageId, contentJson, HASH_LINK_PATTERN, targets);
        return targets;
    }

    @Transactional(rollbackFor = Exception.class)
    public List<OaKbPageLink> refreshLinks(Long tenantId,
                                           Long sourcePageId,
                                           String contentJson,
                                           String contentHtml,
                                           String contentPlain,
                                           List<KbPageLinkTargetDTO> explicitTargets,
                                           String operatorName) {
        Map<Long, String> extracted = extractLinkTargets(sourcePageId, contentJson, contentHtml, contentPlain, explicitTargets);
        pageLinkMapper.deleteBySourcePageId(tenantId, sourcePageId);
        if (extracted.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> candidateIds = new ArrayList<>(extracted.keySet());
        List<OaKbPage> existingTargets = pageMapper.selectByIdsAndTenant(tenantId, candidateIds);
        Map<Long, OaKbPage> validTargets = new LinkedHashMap<>();
        if (existingTargets != null) {
            for (OaKbPage page : existingTargets) {
                if (page != null && page.getPageId() != null && !Objects.equals(page.getPageId(), sourcePageId)) {
                    validTargets.put(page.getPageId(), page);
                }
            }
        }
        if (validTargets.isEmpty()) {
            return Collections.emptyList();
        }
        LocalDateTime now = LocalDateTime.now();
        List<OaKbPageLink> linksToInsert = new ArrayList<>();
        for (Map.Entry<Long, String> entry : extracted.entrySet()) {
            OaKbPage targetPage = validTargets.get(entry.getKey());
            if (targetPage == null) {
                continue;
            }
            OaKbPageLink link = new OaKbPageLink();
            link.setTenantId(tenantId);
            link.setSourcePageId(sourcePageId);
            link.setTargetPageId(targetPage.getPageId());
            String label = StringUtils.hasText(entry.getValue()) ? entry.getValue() : targetPage.getTitle();
            link.setLinkLabel(trimLabel(label));
            link.setDeleted(0);
            link.setVersion(0);
            link.setCreateBy(operatorName);
            link.setCreateTime(now);
            link.setUpdateBy(operatorName);
            link.setUpdateTime(now);
            linksToInsert.add(link);
        }
        if (!linksToInsert.isEmpty()) {
            pageLinkMapper.batchInsert(linksToInsert);
        }
        return linksToInsert;
    }

    public List<KbPageLinkVO> listVisibleOutboundLinks(KbUserPrincipal user, Long pageId) {
        List<OaKbPageLink> rawLinks = pageLinkMapper.selectOutboundLinks(user.getTenantId(), pageId);
        return filterAndBuildLinkVOs(user, rawLinks, true);
    }

    public List<KbPageLinkVO> listVisibleBacklinks(KbUserPrincipal user, Long pageId) {
        List<OaKbPageLink> rawLinks = pageLinkMapper.selectBacklinks(user.getTenantId(), pageId);
        return filterAndBuildLinkVOs(user, rawLinks, false);
    }

    private List<KbPageLinkVO> filterAndBuildLinkVOs(KbUserPrincipal user,
                                                     List<OaKbPageLink> rawLinks,
                                                     boolean outbound) {
        if (rawLinks == null || rawLinks.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> relatedPageIds = new LinkedHashSet<>();
        for (OaKbPageLink link : rawLinks) {
            Long relatedId = outbound ? link.getTargetPageId() : link.getSourcePageId();
            if (relatedId != null) {
                relatedPageIds.add(relatedId);
            }
        }
        if (relatedPageIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<OaKbPage> relatedPages = pageMapper.selectByIdsAndTenant(user.getTenantId(), new ArrayList<>(relatedPageIds));
        if (relatedPages == null || relatedPages.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, OaKbPage> pageMap = new HashMap<>();
        Set<Long> spaceIds = new LinkedHashSet<>();
        for (OaKbPage page : relatedPages) {
            pageMap.put(page.getPageId(), page);
            if (page.getSpaceId() != null) {
                spaceIds.add(page.getSpaceId());
            }
        }

        // 加载涉及空间及其全部页面/权限，确保祖先链 CUSTOM 覆写与空间权限精准评估
        Map<Long, OaKbSpace> spaceMap = new HashMap<>();
        Map<Long, List<OaKbSpaceMember>> spaceMembersMap = new HashMap<>();
        Map<Long, Map<Long, OaKbPage>> spacePagesMap = new HashMap<>();
        Map<Long, List<OaKbPagePermission>> pagePermissionsMap = new HashMap<>();
        if (!spaceIds.isEmpty()) {
            List<Long> spaceIdList = new ArrayList<>(spaceIds);
            List<OaKbSpaceMember> allMembers = spaceMemberMapper.selectByTenantAndSpaceIds(user.getTenantId(), spaceIdList);
            if (allMembers != null) {
                for (OaKbSpaceMember member : allMembers) {
                    spaceMembersMap.computeIfAbsent(member.getSpaceId(), key -> new ArrayList<>()).add(member);
                }
            }
            Set<Long> allLoadedPageIds = new LinkedHashSet<>();
            for (Long sid : spaceIdList) {
                OaKbSpace space = spaceMapper.selectByIdAndTenant(user.getTenantId(), sid);
                if (space != null) {
                    spaceMap.put(sid, space);
                }
                List<OaKbPage> pagesInSpace = pageMapper.selectBySpaceId(user.getTenantId(), sid);
                Map<Long, OaKbPage> mapInSpace = new HashMap<>();
                if (pagesInSpace != null) {
                    for (OaKbPage p : pagesInSpace) {
                        mapInSpace.put(p.getPageId(), p);
                        allLoadedPageIds.add(p.getPageId());
                    }
                }
                spacePagesMap.put(sid, mapInSpace);
            }
            if (!allLoadedPageIds.isEmpty()) {
                List<OaKbPagePermission> perms = pagePermissionMapper.selectByPageIds(
                        user.getTenantId(), new ArrayList<>(allLoadedPageIds));
                if (perms != null) {
                    for (OaKbPagePermission perm : perms) {
                        pagePermissionsMap.computeIfAbsent(perm.getPageId(), key -> new ArrayList<>()).add(perm);
                    }
                }
            }
        }

        List<KbPageLinkVO> visible = new ArrayList<>();
        Set<Long> seenPageIds = new LinkedHashSet<>();
        for (OaKbPageLink link : rawLinks) {
            Long relatedId = outbound ? link.getTargetPageId() : link.getSourcePageId();
            if (relatedId == null || !seenPageIds.add(relatedId)) {
                continue;
            }
            OaKbPage page = pageMap.get(relatedId);
            if (page == null) {
                continue;
            }
            OaKbSpace space = spaceMap.get(page.getSpaceId());
            if (space == null) {
                continue;
            }
            KbRoleLevel role = permissionEvaluator.evaluatePageRole(
                    user,
                    space,
                    spaceMembersMap.getOrDefault(space.getSpaceId(), Collections.emptyList()),
                    page,
                    spacePagesMap.getOrDefault(space.getSpaceId(), Collections.emptyMap()),
                    pagePermissionsMap
            );
            if (!permissionEvaluator.canRead(role)) {
                continue;
            }
            KbPageLinkVO vo = new KbPageLinkVO();
            vo.setPageId(page.getPageId());
            vo.setSpaceId(space.getSpaceId());
            vo.setSpaceName(space.getSpaceName());
            vo.setTitle(page.getTitle());
            vo.setLinkLabel(StringUtils.hasText(link.getLinkLabel()) ? link.getLinkLabel() : page.getTitle());
            vo.setStatus(page.getStatus());
            vo.setUpdateTime(page.getUpdateTime());
            visible.add(vo);
        }
        return visible;
    }

    private void collectWikiPatterns(Long sourcePageId, String content, Map<Long, String> targets) {
        if (!StringUtils.hasText(content)) {
            return;
        }
        Matcher matcher = WIKI_LINK_PATTERN.matcher(content);
        while (matcher.find()) {
            Long targetId = parsePositiveLong(matcher.group(1));
            if (targetId == null || Objects.equals(targetId, sourcePageId)) {
                continue;
            }
            String label = trimLabel(matcher.group(2));
            String existing = targets.get(targetId);
            if (existing == null || (!StringUtils.hasText(existing) && StringUtils.hasText(label))) {
                targets.put(targetId, label);
            }
        }
    }

    private void collectIdPattern(Long sourcePageId, String content, Pattern pattern, Map<Long, String> targets) {
        if (!StringUtils.hasText(content)) {
            return;
        }
        Matcher matcher = pattern.matcher(content);
        while (matcher.find()) {
            Long targetId = parsePositiveLong(matcher.group(1));
            if (targetId == null || Objects.equals(targetId, sourcePageId)) {
                continue;
            }
            targets.putIfAbsent(targetId, "");
        }
    }

    private Long parsePositiveLong(String text) {
        if (!StringUtils.hasText(text)) {
            return null;
        }
        try {
            long value = Long.parseLong(text.trim());
            return value > 0L ? value : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String trimLabel(String label) {
        if (!StringUtils.hasText(label)) {
            return "";
        }
        String trimmed = label.trim();
        return trimmed.length() > 255 ? trimmed.substring(0, 255) : trimmed;
    }
}
