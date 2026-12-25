package com.cloudflow.hr.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.redis.lock.DistributedLock;
import com.cloudflow.hr.domain.dto.benefit.HrMallItemDTO;
import com.cloudflow.hr.domain.dto.benefit.HrMallItemQueryDTO;
import com.cloudflow.hr.domain.entity.HrMallItem;
import com.cloudflow.hr.domain.vo.benefit.HrMallItemVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrMallItemMapper;
import com.cloudflow.hr.service.HrDomainGuardService;
import com.cloudflow.hr.service.IHrMallItemService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class HrMallItemServiceImpl implements IHrMallItemService {

    private final HrMallItemMapper itemMapper;
    private final HrDomainGuardService guardService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createItem(HrMallItemDTO dto) {
        HrMallItem item = objectMapper.convertValue(dto, HrMallItem.class);
        item.setTenantId(guardService.currentTenantId());
        if (!StringUtils.hasText(item.getItemNo())) {
            item.setItemNo("MI-" + System.currentTimeMillis());
        }
        if (!StringUtils.hasText(item.getStatus())) {
            item.setStatus("OFF_SHELF");
        }
        if (item.getStock() == null) {
            item.setStock(0);
        }
        if (item.getSalesCount() == null) {
            item.setSalesCount(0);
        }
        if (item.getSortOrder() == null) {
            item.setSortOrder(0);
        }
        item.setDeleted(0);
        item.setVersion(0);
        String userName = guardService.currentUserName();
        LocalDateTime now = LocalDateTime.now();
        item.setCreateBy(userName);
        item.setUpdateBy(userName);
        item.setCreateTime(now);
        item.setUpdateTime(now);
        itemMapper.insert(item);
        guardService.writeAuditLog("hr_mall_item", item.getId(), "CREATE", null, item);
        return item.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "更新商品")
    public void updateItem(Long itemId, HrMallItemDTO dto) {
        HrMallItem existing = requireItem(itemId);
        if (dto.getItemName() != null) {
            existing.setItemName(dto.getItemName());
        }
        if (dto.getCategory() != null) {
            existing.setCategory(dto.getCategory());
        }
        if (dto.getPointPrice() != null) {
            existing.setPointPrice(dto.getPointPrice());
        }
        if (dto.getStock() != null) {
            existing.setStock(dto.getStock());
        }
        if (dto.getSortOrder() != null) {
            existing.setSortOrder(dto.getSortOrder());
        }
        if (dto.getCoverImage() != null) {
            existing.setCoverImage(dto.getCoverImage());
        }
        if (dto.getImages() != null) {
            existing.setImages(dto.getImages());
        }
        if (dto.getDetailHtml() != null) {
            existing.setDetailHtml(dto.getDetailHtml());
        }
        if (dto.getApprovalThreshold() != null) {
            existing.setApprovalThreshold(dto.getApprovalThreshold());
        }
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        itemMapper.updateById(existing);
        guardService.writeAuditLog("hr_mall_item", itemId, "UPDATE", null, existing);
    }

    @Override
    public PageResult<HrMallItemVO> page(HrMallItemQueryDTO query) {
        int pageNum = query != null && query.getPageNum() != null && query.getPageNum() > 0 ? query.getPageNum() : 1;
        int pageSize = query != null && query.getPageSize() != null && query.getPageSize() > 0 ? Math.min(query.getPageSize(), 200) : 20;
        IPage<HrMallItem> page = itemMapper.selectItemPage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                query == null ? null : query.getItemName(),
                query == null ? null : query.getCategory(),
                query == null ? null : query.getStatus());
        List<HrMallItemVO> items = page.getRecords().stream()
                .map(row -> objectMapper.convertValue(row, HrMallItemVO.class))
                .toList();
        return PageResult.of(items, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public HrMallItemVO get(Long itemId) {
        HrMallItem entity = requireItem(itemId);
        return objectMapper.convertValue(entity, HrMallItemVO.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void onShelf(Long itemId) {
        UpdateWrapper<HrMallItem> uw = new UpdateWrapper<>();
        uw.eq("id", itemId).eq("tenant_id", guardService.currentTenantId()).eq("deleted", 0)
                .set("status", "ON_SHELF")
                .set("update_time", LocalDateTime.now())
                .set("update_by", guardService.currentUserName());
        int rows = itemMapper.update(null, uw);
        if (rows == 0) {
            throw new HrBusinessException("MALL_ITEM_NOT_FOUND", "商品不存在：" + itemId);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void offShelf(Long itemId) {
        UpdateWrapper<HrMallItem> uw = new UpdateWrapper<>();
        uw.eq("id", itemId).eq("tenant_id", guardService.currentTenantId()).eq("deleted", 0)
                .set("status", "OFF_SHELF")
                .set("update_time", LocalDateTime.now())
                .set("update_by", guardService.currentUserName());
        int rows = itemMapper.update(null, uw);
        if (rows == 0) {
            throw new HrBusinessException("MALL_ITEM_NOT_FOUND", "商品不存在：" + itemId);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DistributedLock(key = "'mall:item:' + #itemId + ':stock'", waitMs = 200, leaseMs = 5000)
    public int deductStock(Long itemId, Integer quantity) {
        if (quantity == null || quantity <= 0) {
            throw new HrBusinessException("INVALID_QUANTITY", "数量必须为正数");
        }
        int rows = itemMapper.deductStock(itemId, guardService.currentTenantId(), quantity);
        if (rows == 0) {
            throw new HrBusinessException("INSUFFICIENT_STOCK", "商品库存不足或已下架：" + itemId);
        }
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int restoreStock(Long itemId, Integer quantity) {
        if (quantity == null || quantity <= 0) {
            return 0;
        }
        return itemMapper.restoreStock(itemId, guardService.currentTenantId(), quantity);
    }

    private HrMallItem requireItem(Long itemId) {
        HrMallItem row = itemId == null ? null : itemMapper.selectById(itemId);
        if (row == null || Objects.equals(row.getDeleted(), 1)
                || !Objects.equals(row.getTenantId(), guardService.currentTenantId())) {
            throw new HrBusinessException("MALL_ITEM_NOT_FOUND", "商品不存在：" + itemId);
        }
        return row;
    }
}
