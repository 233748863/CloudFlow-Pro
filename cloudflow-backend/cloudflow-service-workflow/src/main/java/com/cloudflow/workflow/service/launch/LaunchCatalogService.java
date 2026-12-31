package com.cloudflow.workflow.service.launch;

import com.cloudflow.common.workflow.callback.registry.BusinessTypeDef;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeRegistry;
import com.cloudflow.workflow.domain.entity.WfCategory;
import com.cloudflow.workflow.domain.entity.WfMetricHourly;
import com.cloudflow.workflow.domain.vo.launch.LaunchVos.CatalogCategoryVO;
import com.cloudflow.workflow.domain.vo.launch.LaunchVos.CatalogProcessItemVO;
import com.cloudflow.workflow.domain.vo.launch.LaunchVos.LaunchCatalogVO;
import com.cloudflow.workflow.mapper.LaunchQueryMapper;
import com.cloudflow.workflow.mapper.WfCategoryMapper;
import com.cloudflow.workflow.mapper.WfMetricHourlyMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * 发起申请大厅聚合服务（单 SQL 零 N+1 加载全量已发布流程、多级分类树、个人收藏与最近草稿）。
 */
@Service
@RequiredArgsConstructor
public class LaunchCatalogService {

    private static final String FAV_KEY_PREFIX = "wf:v2:launch:fav:";

    private final LaunchQueryMapper launchQueryMapper;
    private final WfCategoryMapper categoryMapper;
    private final WfMetricHourlyMapper metricHourlyMapper;
    private final BusinessTypeRegistry businessTypeRegistry;
    private final StringRedisTemplate redisTemplate;

    public LaunchCatalogVO getCatalog(Long tenantId, Long userId) {
        LaunchCatalogVO vo = new LaunchCatalogVO();
        List<CatalogProcessItemVO> items = launchQueryMapper.selectActiveLaunchCatalog(tenantId);
        Set<String> favIds = getFavorites(tenantId, userId);

        Map<String, Long> avgDurationMap = new HashMap<>();
        List<WfMetricHourly> avgs = metricHourlyMapper.selectProcessAvgDuration(tenantId, LocalDateTime.now().minusDays(30));
        for (WfMetricHourly m : avgs) {
            if (m.getProcessKey() != null && m.getAvgDurationMs() != null) {
                avgDurationMap.put(m.getProcessKey(), m.getAvgDurationMs());
            }
        }

        Map<Long, Integer> catCounts = new HashMap<>();
        for (CatalogProcessItemVO item : items) {
            item.setFavorite(favIds.contains(item.getDefinitionId()));
            item.setAvgDurationMs(avgDurationMap.getOrDefault(item.getProcessKey(), 0L));
            if (item.getBusinessType() != null) {
                BusinessTypeDef def = businessTypeRegistry.find(item.getBusinessType()).orElse(null);
                if (def != null) {
                    item.setBusinessModule(def.getModule() != null ? def.getModule().toUpperCase() : "WORKFLOW");
                }
            } else {
                item.setBusinessModule("WORKFLOW");
            }
            if (item.getCategoryId() != null) {
                catCounts.merge(item.getCategoryId(), 1, Integer::sum);
            }
        }

        vo.setItems(items);
        vo.setCategories(buildCategoryTree(categoryMapper.selectAllActiveByTenant(tenantId), catCounts));
        vo.setFavoriteDefinitionIds(new ArrayList<>(favIds));
        vo.setRecentDefinitionIds(launchQueryMapper.selectRecentInitiatedDefinitionIds(tenantId, userId, 8));
        vo.setRecentDrafts(launchQueryMapper.selectRecentDraftBriefs(tenantId, userId, 3));
        return vo;
    }

    public boolean toggleFavorite(Long tenantId, Long userId, String definitionId) {
        String key = FAV_KEY_PREFIX + tenantId + ":" + userId;
        Boolean member = redisTemplate.opsForSet().isMember(key, definitionId);
        if (Boolean.TRUE.equals(member)) {
            redisTemplate.opsForSet().remove(key, definitionId);
            return false;
        }
        redisTemplate.opsForSet().add(key, definitionId);
        return true;
    }

    private Set<String> getFavorites(Long tenantId, Long userId) {
        if (userId == null) {
            return Set.of();
        }
        try {
            Set<String> members = redisTemplate.opsForSet().members(FAV_KEY_PREFIX + tenantId + ":" + userId);
            return members != null ? new LinkedHashSet<>(members) : Set.of();
        } catch (Exception ignored) {
            return Set.of();
        }
    }

    private List<CatalogCategoryVO> buildCategoryTree(List<WfCategory> flat, Map<Long, Integer> counts) {
        Map<Long, CatalogCategoryVO> map = new HashMap<>();
        for (WfCategory c : flat) {
            CatalogCategoryVO node = new CatalogCategoryVO();
            node.setCategoryId(c.getCategoryId());
            node.setParentId(c.getParentId());
            node.setCategoryCode(c.getCategoryCode());
            node.setCategoryName(c.getCategoryName());
            node.setIcon(c.getIcon());
            node.setSortOrder(c.getSortOrder());
            node.setProcessCount(counts.getOrDefault(c.getCategoryId(), 0));
            map.put(c.getCategoryId(), node);
        }
        List<CatalogCategoryVO> roots = new ArrayList<>();
        for (WfCategory c : flat) {
            CatalogCategoryVO node = map.get(c.getCategoryId());
            CatalogCategoryVO parent = c.getParentId() != null && c.getParentId() > 0L ? map.get(c.getParentId()) : null;
            if (parent != null) {
                parent.getChildren().add(node);
                parent.setProcessCount(parent.getProcessCount() + node.getProcessCount());
            } else {
                roots.add(node);
            }
        }
        return roots;
    }
}
