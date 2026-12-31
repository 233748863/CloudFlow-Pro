package com.cloudflow.workflow.service.definition;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.workflow.domain.dto.definition.DefinitionDtos.CategorySaveReq;
import com.cloudflow.workflow.domain.entity.WfCategory;
import com.cloudflow.workflow.domain.vo.definition.DefinitionVos.CategoryTreeVO;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfCategoryMapper;
import com.cloudflow.workflow.mapper.WfDefinitionMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 多级流程分类树维护服务。
 */
@Service
@RequiredArgsConstructor
public class CategoryService {

    private final WfCategoryMapper categoryMapper;
    private final WfDefinitionMapper definitionMapper;

    public List<CategoryTreeVO> getTree(Long tenantId) {
        List<WfCategory> flat = categoryMapper.selectAllByTenant(tenantId);
        Map<Long, CategoryTreeVO> map = new HashMap<>();
        for (WfCategory c : flat) {
            CategoryTreeVO node = new CategoryTreeVO();
            node.setCategoryId(c.getCategoryId());
            node.setParentId(c.getParentId());
            node.setAncestors(c.getAncestors());
            node.setCategoryCode(c.getCategoryCode());
            node.setCategoryName(c.getCategoryName());
            node.setIcon(c.getIcon());
            node.setSortOrder(c.getSortOrder());
            node.setStatus(c.getStatus());
            node.setRemark(c.getRemark());
            node.setDefinitionCount(definitionMapper.countByCategory(tenantId, c.getCategoryId()));
            map.put(c.getCategoryId(), node);
        }
        List<CategoryTreeVO> roots = new ArrayList<>();
        for (WfCategory c : flat) {
            CategoryTreeVO node = map.get(c.getCategoryId());
            CategoryTreeVO parent = c.getParentId() != null && c.getParentId() > 0L ? map.get(c.getParentId()) : null;
            if (parent != null) {
                parent.getChildren().add(node);
            } else {
                roots.add(node);
            }
        }
        return roots;
    }

    @Transactional(rollbackFor = Exception.class)
    public CategoryTreeVO create(Long tenantId, CategorySaveReq req) {
        if (req == null || req.getCategoryName() == null || req.getCategoryName().isBlank()) {
            throw WorkflowException.validationError("分类名称不能为空");
        }
        String code = req.getCategoryCode() != null && !req.getCategoryCode().isBlank()
                ? req.getCategoryCode().trim() : ("CAT_" + System.currentTimeMillis());
        if (categoryMapper.selectByTenantAndCode(tenantId, code) != null) {
            throw WorkflowException.conflict("分类编码已存在: " + code);
        }
        long parentId = req.getParentId() != null ? req.getParentId() : 0L;
        String ancestors = "0";
        if (parentId > 0L) {
            WfCategory parent = categoryMapper.selectById(parentId);
            if (parent == null || !Objects.equals(parent.getTenantId(), tenantId)) {
                throw WorkflowException.notFound("父级分类不存在");
            }
            ancestors = parent.getAncestors() + "," + parentId;
        }
        WfCategory entity = new WfCategory();
        entity.setTenantId(tenantId);
        entity.setParentId(parentId);
        entity.setAncestors(ancestors);
        entity.setCategoryCode(code);
        entity.setCategoryName(req.getCategoryName().trim());
        entity.setIcon(req.getIcon() != null ? req.getIcon() : "folder");
        entity.setSortOrder(req.getSortOrder() != null ? req.getSortOrder() : 0);
        entity.setStatus(req.getStatus() != null ? req.getStatus() : "ACTIVE");
        entity.setRemark(req.getRemark());
        entity.setCreateBy(UserContext.getUserName());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateBy(UserContext.getUserName());
        entity.setUpdateTime(LocalDateTime.now());
        categoryMapper.insert(entity);

        CategoryTreeVO vo = new CategoryTreeVO();
        vo.setCategoryId(entity.getCategoryId());
        vo.setParentId(entity.getParentId());
        vo.setAncestors(entity.getAncestors());
        vo.setCategoryCode(entity.getCategoryCode());
        vo.setCategoryName(entity.getCategoryName());
        vo.setIcon(entity.getIcon());
        vo.setSortOrder(entity.getSortOrder());
        vo.setStatus(entity.getStatus());
        vo.setRemark(entity.getRemark());
        return vo;
    }

    @Transactional(rollbackFor = Exception.class)
    public CategoryTreeVO update(Long tenantId, Long categoryId, CategorySaveReq req) {
        WfCategory entity = categoryMapper.selectById(categoryId);
        if (entity == null || !Objects.equals(entity.getTenantId(), tenantId)) {
            throw WorkflowException.notFound("分类不存在");
        }
        if (req.getCategoryName() != null && !req.getCategoryName().isBlank()) {
            entity.setCategoryName(req.getCategoryName().trim());
        }
        if (req.getIcon() != null) {
            entity.setIcon(req.getIcon());
        }
        if (req.getSortOrder() != null) {
            entity.setSortOrder(req.getSortOrder());
        }
        if (req.getStatus() != null) {
            entity.setStatus(req.getStatus());
        }
        if (req.getRemark() != null) {
            entity.setRemark(req.getRemark());
        }
        entity.setUpdateBy(UserContext.getUserName());
        entity.setUpdateTime(LocalDateTime.now());
        categoryMapper.updateById(entity);

        CategoryTreeVO vo = new CategoryTreeVO();
        vo.setCategoryId(entity.getCategoryId());
        vo.setParentId(entity.getParentId());
        vo.setAncestors(entity.getAncestors());
        vo.setCategoryCode(entity.getCategoryCode());
        vo.setCategoryName(entity.getCategoryName());
        vo.setIcon(entity.getIcon());
        vo.setSortOrder(entity.getSortOrder());
        vo.setStatus(entity.getStatus());
        vo.setRemark(entity.getRemark());
        return vo;
    }

    @Audit(name = "删除流程分类", spel = "#categoryId", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long tenantId, Long categoryId) {
        WfCategory entity = categoryMapper.selectById(categoryId);
        if (entity == null || !Objects.equals(entity.getTenantId(), tenantId)) {
            throw WorkflowException.notFound("分类不存在");
        }
        if (categoryMapper.countChildren(tenantId, categoryId) > 0) {
            throw WorkflowException.conflict("该分类下存在子分类，请先删除或迁移子分类");
        }
        if (categoryMapper.countBoundDefinitions(tenantId, categoryId) > 0) {
            throw WorkflowException.conflict("该分类下存在已绑定流程，请先迁移流程后再删除");
        }
        categoryMapper.deleteById(categoryId);
    }
}
