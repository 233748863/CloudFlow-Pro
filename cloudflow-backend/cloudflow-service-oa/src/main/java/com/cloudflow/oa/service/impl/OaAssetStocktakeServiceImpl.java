package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.oa.domain.OaAssetMovement;
import com.cloudflow.oa.domain.OaAssetStocktake;
import com.cloudflow.oa.domain.OaAssetStocktakeItem;
import com.cloudflow.oa.domain.SysAsset;
import com.cloudflow.oa.domain.SysAssetLog;
import com.cloudflow.oa.domain.dto.AssetStocktakeCheckDTO;
import com.cloudflow.oa.domain.dto.AssetStocktakeCreateDTO;
import com.cloudflow.oa.domain.vo.AssetStocktakeDetailVO;
import com.cloudflow.oa.domain.vo.AssetStocktakeItemVO;
import com.cloudflow.oa.domain.vo.AssetStocktakeVO;
import com.cloudflow.oa.mapper.OaAssetMovementMapper;
import com.cloudflow.oa.mapper.OaAssetStocktakeItemMapper;
import com.cloudflow.oa.mapper.OaAssetStocktakeMapper;
import com.cloudflow.oa.mapper.SysAssetLogMapper;
import com.cloudflow.oa.mapper.SysAssetMapper;
import com.cloudflow.oa.service.OaAssetStocktakeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 固定资产盘点闭环服务实现。
 */
@Service
@RequiredArgsConstructor
public class OaAssetStocktakeServiceImpl implements OaAssetStocktakeService {

    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final String RESULT_PENDING = "PENDING";
    public static final String RESULT_MATCHED = "MATCHED";
    public static final String RESULT_SURPLUS = "SURPLUS";
    public static final String RESULT_SHORTAGE = "SHORTAGE";
    public static final String RESULT_DAMAGED = "DAMAGED";

    private static final Set<String> VALID_CHECK_RESULTS = Set.of(
            RESULT_MATCHED, RESULT_SURPLUS, RESULT_SHORTAGE, RESULT_DAMAGED
    );
    private static final Set<String> TERMINAL_ASSET_STATUSES = Set.of(
            "SCRAPPED", "DISPOSED", "LOST"
    );

    private final OaAssetStocktakeMapper stocktakeMapper;
    private final OaAssetStocktakeItemMapper itemMapper;
    private final SysAssetMapper assetMapper;
    private final SysAssetLogMapper assetLogMapper;
    private final OaAssetMovementMapper movementMapper;

    @Override
    public PageResult<AssetStocktakeVO> page(OaAssetStocktake query, PageQuery pageQuery) {
        Long tenantId = OaRecordSupport.tenantId();
        LambdaQueryWrapper<OaAssetStocktake> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaAssetStocktake::getTenantId, tenantId)
                .eq(OaAssetStocktake::getDeleted, 0);
        if (query != null) {
            if (StringUtils.hasText(query.getStocktakeNo())) {
                wrapper.like(OaAssetStocktake::getStocktakeNo, query.getStocktakeNo().trim());
            }
            if (StringUtils.hasText(query.getTitle())) {
                wrapper.like(OaAssetStocktake::getTitle, query.getTitle().trim());
            }
            if (StringUtils.hasText(query.getStatus())) {
                wrapper.eq(OaAssetStocktake::getStatus, query.getStatus().trim());
            }
            if (query.getScopeDeptId() != null) {
                wrapper.eq(OaAssetStocktake::getScopeDeptId, query.getScopeDeptId());
            }
            if (query.getScopeCategoryId() != null) {
                wrapper.eq(OaAssetStocktake::getScopeCategoryId, query.getScopeCategoryId());
            }
            if (query.getOwnerId() != null) {
                wrapper.eq(OaAssetStocktake::getOwnerId, query.getOwnerId());
            }
        }
        wrapper.orderByDesc(OaAssetStocktake::getCreateTime)
                .orderByDesc(OaAssetStocktake::getStocktakeId);

        Page<OaAssetStocktake> page = stocktakeMapper.selectPage(pageQuery.build(), wrapper);
        List<AssetStocktakeVO> voList = new ArrayList<>();
        for (OaAssetStocktake record : page.getRecords()) {
            voList.add(toStocktakeVO(record));
        }
        Page<AssetStocktakeVO> voPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        voPage.setRecords(voList);
        return PageResult.build(voPage);
    }

    @Override
    public AssetStocktakeDetailVO detail(Long stocktakeId) {
        OaAssetStocktake stocktake = OaRecordSupport.active(stocktakeMapper.selectById(stocktakeId));
        List<OaAssetStocktakeItem> items = itemMapper.selectByStocktakeId(stocktake.getTenantId(), stocktake.getStocktakeId());
        return toDetailVO(stocktake, items);
    }

    @Override
    @Audit(name = "创建固定资产盘点计划", spel = "#dto.title")
    @Transactional(rollbackFor = Exception.class)
    public Long create(AssetStocktakeCreateDTO dto) {
        OaRecordSupport.require(dto, "盘点计划参数不能为空");
        String title = OaRecordSupport.text(dto.getTitle(), 120, "盘点计划名称");
        LocalDate planDate = OaRecordSupport.require(dto.getPlanDate(), "计划盘点日期不能为空");

        Long tenantId = OaRecordSupport.tenantId();
        LocalDateTime now = LocalDateTime.now();
        String operator = OaRecordSupport.userName();

        List<SysAsset> activeAssets = assetMapper.selectActiveForStocktake(
                tenantId, TERMINAL_ASSET_STATUSES, dto.getScopeDeptId(), dto.getScopeCategoryId());

        OaAssetStocktake stocktake = new OaAssetStocktake();
        OaRecordSupport.create(stocktake, "stocktakeId");
        stocktake.setStocktakeNo(OaCustodyBorrowSupport.generateDailySeqNo("PD", stocktakeMapper.selectTodayMaxSeq(tenantId)));
        stocktake.setTitle(title);
        stocktake.setScopeDeptId(dto.getScopeDeptId());
        stocktake.setScopeCategoryId(dto.getScopeCategoryId());
        stocktake.setPlanDate(planDate);
        stocktake.setStatus(STATUS_DRAFT);
        stocktake.setTotalCount(activeAssets.size());
        stocktake.setMatchedCount(0);
        stocktake.setSurplusCount(0);
        stocktake.setShortageCount(0);
        stocktake.setOwnerId(dto.getOwnerId() != null ? dto.getOwnerId() : UserContext.getUserId());
        stocktake.setOwnerName(StringUtils.hasText(dto.getOwnerName()) ? dto.getOwnerName().trim() : operator);
        stocktake.setRemark(dto.getRemark());
        stocktake.setCompletedTime(null);
        OaRecordSupport.saved(stocktakeMapper.insert(stocktake));

        for (SysAsset asset : activeAssets) {
            OaAssetStocktakeItem item = new OaAssetStocktakeItem();
            item.setTenantId(tenantId);
            item.setStocktakeId(stocktake.getStocktakeId());
            item.setAssetId(asset.getAssetId());
            item.setAssetCode(asset.getAssetCode());
            item.setAssetName(asset.getName());
            item.setExpectedLocation(asset.getLocation());
            item.setActualLocation(null);
            item.setExpectedCustodianId(asset.getCustodianId() != null ? asset.getCustodianId() : asset.getOwnerId());
            item.setActualCustodianId(null);
            item.setCheckResult(RESULT_PENDING);
            item.setCheckedBy(null);
            item.setCheckedTime(null);
            item.setMovementId(null);
            item.setRemark(null);
            item.setDeleted(0);
            item.setCreateBy(operator);
            item.setCreateTime(now);
            item.setUpdateBy(operator);
            item.setUpdateTime(now);
            OaRecordSupport.saved(itemMapper.insert(item));
        }

        return stocktake.getStocktakeId();
    }

    @Override
    @Audit(name = "确认固定资产盘点结果", spel = "#stocktakeId")
    @Transactional(rollbackFor = Exception.class)
    public AssetStocktakeDetailVO recordCheck(Long stocktakeId, AssetStocktakeCheckDTO dto) {
        OaRecordSupport.require(dto, "盘点确认参数不能为空");
        Long tenantId = OaRecordSupport.tenantId();
        OaAssetStocktake stocktake = OaRecordSupport.active(stocktakeMapper.selectForUpdate(stocktakeId, tenantId));
        if (STATUS_COMPLETED.equals(stocktake.getStatus()) || STATUS_CANCELLED.equals(stocktake.getStatus())) {
            throw new IllegalArgumentException("已完成或已取消的盘点单不允许再登记盘点结果");
        }

        List<AssetStocktakeCheckDTO.CheckItem> checkItems = resolveCheckItems(dto);
        if (checkItems.isEmpty()) {
            throw new IllegalArgumentException("请至少提供一条待确认的盘点明细");
        }

        List<OaAssetStocktakeItem> persistedItems = itemMapper.selectByStocktakeId(tenantId, stocktakeId);
        Map<Long, OaAssetStocktakeItem> byItemId = new HashMap<>();
        Map<Long, OaAssetStocktakeItem> byAssetId = new HashMap<>();
        Map<String, OaAssetStocktakeItem> byAssetCode = new HashMap<>();
        for (OaAssetStocktakeItem item : persistedItems) {
            byItemId.put(item.getItemId(), item);
            if (item.getAssetId() != null) {
                byAssetId.put(item.getAssetId(), item);
            }
            if (StringUtils.hasText(item.getAssetCode())) {
                byAssetCode.put(item.getAssetCode().trim(), item);
            }
        }

        LocalDateTime now = LocalDateTime.now();
        String operator = OaRecordSupport.userName();

        for (AssetStocktakeCheckDTO.CheckItem checkItem : checkItems) {
            String result = OaRecordSupport.code(checkItem.getCheckResult(), null, VALID_CHECK_RESULTS);
            OaAssetStocktakeItem target = locateItem(checkItem, byItemId, byAssetId, byAssetCode);
            if (target == null) {
                throw new IllegalArgumentException("未在当前盘点单中找到匹配的资产明细");
            }
            target.setCheckResult(result);
            if (checkItem.getActualLocation() != null) {
                target.setActualLocation(checkItem.getActualLocation().trim());
            } else if (RESULT_MATCHED.equals(result) && target.getActualLocation() == null) {
                target.setActualLocation(target.getExpectedLocation());
            }
            if (checkItem.getActualCustodianId() != null) {
                target.setActualCustodianId(checkItem.getActualCustodianId());
            } else if (RESULT_MATCHED.equals(result) && target.getActualCustodianId() == null) {
                target.setActualCustodianId(target.getExpectedCustodianId());
            }
            if (checkItem.getRemark() != null) {
                target.setRemark(checkItem.getRemark().trim());
            }
            target.setCheckedBy(operator);
            target.setCheckedTime(now);
            target.setUpdateBy(operator);
            target.setUpdateTime(now);
            OaRecordSupport.saved(itemMapper.updateById(target));
        }

        if (STATUS_DRAFT.equals(stocktake.getStatus())) {
            stocktake.setStatus(STATUS_IN_PROGRESS);
        }
        recalculateCounts(stocktake, persistedItems);
        OaRecordSupport.touch(stocktake);
        OaRecordSupport.saved(stocktakeMapper.updateById(stocktake));
        return toDetailVO(stocktake, persistedItems);
    }

    @Override
    @Audit(name = "完成固定资产盘点并生成盘亏异动", spel = "#stocktakeId", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public AssetStocktakeDetailVO finalizeStocktake(Long stocktakeId) {
        Long tenantId = OaRecordSupport.tenantId();
        OaAssetStocktake stocktake = OaRecordSupport.active(stocktakeMapper.selectForUpdate(stocktakeId, tenantId));
        if (STATUS_CANCELLED.equals(stocktake.getStatus())) {
            throw new IllegalArgumentException("已取消的盘点单不能完成结单");
        }
        List<OaAssetStocktakeItem> items = itemMapper.selectByStocktakeId(tenantId, stocktakeId);
        if (STATUS_COMPLETED.equals(stocktake.getStatus())) {
            return toDetailVO(stocktake, items);
        }

        for (OaAssetStocktakeItem item : items) {
            if (RESULT_PENDING.equals(item.getCheckResult())) {
                throw new IllegalArgumentException("仍有未盘点确认的资产明细(" + item.getAssetCode() + ")，请先完成全部盘点");
            }
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDate today = LocalDate.now();
        String operator = OaRecordSupport.userName();
        Long operatorId = UserContext.getUserId();

        for (OaAssetStocktakeItem item : items) {
            writeStocktakeAssetLog(tenantId, stocktake, item, operatorId, now);
            if (RESULT_SHORTAGE.equals(item.getCheckResult()) && item.getMovementId() == null) {
                Long movementId = createLostDraftMovement(tenantId, stocktake, item, today);
                item.setMovementId(movementId);
                item.setUpdateBy(operator);
                item.setUpdateTime(now);
                OaRecordSupport.saved(itemMapper.updateById(item));
            }
        }

        recalculateCounts(stocktake, items);
        stocktake.setStatus(STATUS_COMPLETED);
        stocktake.setCompletedTime(now);
        OaRecordSupport.touch(stocktake);
        OaRecordSupport.saved(stocktakeMapper.updateById(stocktake));
        return toDetailVO(stocktake, items);
    }

    private List<AssetStocktakeCheckDTO.CheckItem> resolveCheckItems(AssetStocktakeCheckDTO dto) {
        if (dto.getItems() != null && !dto.getItems().isEmpty()) {
            return dto.getItems();
        }
        if (dto.getItemId() != null || dto.getAssetId() != null || StringUtils.hasText(dto.getAssetCode())) {
            AssetStocktakeCheckDTO.CheckItem single = new AssetStocktakeCheckDTO.CheckItem();
            single.setItemId(dto.getItemId());
            single.setAssetId(dto.getAssetId());
            single.setAssetCode(dto.getAssetCode());
            single.setCheckResult(dto.getCheckResult());
            single.setActualLocation(dto.getActualLocation());
            single.setActualCustodianId(dto.getActualCustodianId());
            single.setRemark(dto.getRemark());
            return List.of(single);
        }
        return List.of();
    }

    private OaAssetStocktakeItem locateItem(AssetStocktakeCheckDTO.CheckItem checkItem,
                                            Map<Long, OaAssetStocktakeItem> byItemId,
                                            Map<Long, OaAssetStocktakeItem> byAssetId,
                                            Map<String, OaAssetStocktakeItem> byAssetCode) {
        if (checkItem.getItemId() != null) {
            return byItemId.get(checkItem.getItemId());
        }
        if (checkItem.getAssetId() != null) {
            return byAssetId.get(checkItem.getAssetId());
        }
        if (StringUtils.hasText(checkItem.getAssetCode())) {
            return byAssetCode.get(checkItem.getAssetCode().trim());
        }
        return null;
    }

    private void recalculateCounts(OaAssetStocktake stocktake, List<OaAssetStocktakeItem> items) {
        int total = items.size();
        int matched = 0;
        int surplus = 0;
        int shortage = 0;
        for (OaAssetStocktakeItem item : items) {
            String result = item.getCheckResult();
            if (RESULT_MATCHED.equals(result)) {
                matched++;
            } else if (RESULT_SURPLUS.equals(result)) {
                surplus++;
            } else if (RESULT_SHORTAGE.equals(result)) {
                shortage++;
            }
        }
        stocktake.setTotalCount(total);
        stocktake.setMatchedCount(matched);
        stocktake.setSurplusCount(surplus);
        stocktake.setShortageCount(shortage);
    }

    private void writeStocktakeAssetLog(Long tenantId,
                                        OaAssetStocktake stocktake,
                                        OaAssetStocktakeItem item,
                                        Long operatorId,
                                        LocalDateTime now) {
        SysAssetLog assetLog = new SysAssetLog();
        assetLog.setTenantId(tenantId);
        assetLog.setRefId(item.getAssetId());
        assetLog.setRefType("1");
        assetLog.setType("盘点");
        assetLog.setQuantityChange(0);
        assetLog.setOperatorId(operatorId);
        assetLog.setTargetId(item.getActualCustodianId() != null ? item.getActualCustodianId() : item.getExpectedCustodianId());
        String detail = StringUtils.hasText(item.getRemark()) ? "，说明：" + item.getRemark() : "";
        assetLog.setRemark("固定资产盘点[" + stocktake.getStocktakeNo() + "]，结果：" + item.getCheckResult() + detail);
        assetLog.setCreateTime(now);
        OaRecordSupport.saved(assetLogMapper.insert(assetLog));
    }

    private Long createLostDraftMovement(Long tenantId,
                                         OaAssetStocktake stocktake,
                                         OaAssetStocktakeItem item,
                                         LocalDate today) {
        SysAsset asset = assetMapper.selectById(item.getAssetId());
        OaAssetMovement movement = new OaAssetMovement();
        OaRecordSupport.create(movement, "movementId");
        movement.setTenantId(tenantId);
        movement.setMovementNo("DB" + UUID.randomUUID().toString().replace("-", ""));
        movement.setAssetId(item.getAssetId());
        movement.setPurpose("LOST");
        movement.setStatus(STATUS_DRAFT);
        movement.setInstanceId(null);
        movement.setMovementDate(today);
        if (asset != null) {
            movement.setFromCustodianId(asset.getCustodianId() != null ? asset.getCustodianId() : asset.getOwnerId());
            movement.setFromCustodianName(asset.getCustodianName());
            movement.setFromDeptId(asset.getDeptId());
            movement.setFromLocation(asset.getLocation());
        } else {
            movement.setFromCustodianId(item.getExpectedCustodianId());
            movement.setFromLocation(item.getExpectedLocation());
        }
        String extra = StringUtils.hasText(item.getRemark()) ? "：" + item.getRemark() : "";
        movement.setReason("固定资产盘点[" + stocktake.getStocktakeNo() + "]盘亏自动生成" + extra);
        OaRecordSupport.saved(movementMapper.insert(movement));
        return movement.getMovementId();
    }

    private AssetStocktakeVO toStocktakeVO(OaAssetStocktake entity) {
        AssetStocktakeVO vo = new AssetStocktakeVO();
        vo.setStocktakeId(entity.getStocktakeId());
        vo.setStocktakeNo(entity.getStocktakeNo());
        vo.setTitle(entity.getTitle());
        vo.setScopeDeptId(entity.getScopeDeptId());
        vo.setScopeCategoryId(entity.getScopeCategoryId());
        vo.setPlanDate(entity.getPlanDate());
        vo.setStatus(entity.getStatus());
        vo.setTotalCount(entity.getTotalCount());
        vo.setMatchedCount(entity.getMatchedCount());
        vo.setSurplusCount(entity.getSurplusCount());
        vo.setShortageCount(entity.getShortageCount());
        vo.setOwnerId(entity.getOwnerId());
        vo.setOwnerName(entity.getOwnerName());
        vo.setRemark(entity.getRemark());
        vo.setCompletedTime(entity.getCompletedTime());
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateBy(entity.getUpdateBy());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    private AssetStocktakeItemVO toItemVO(OaAssetStocktakeItem entity) {
        AssetStocktakeItemVO vo = new AssetStocktakeItemVO();
        vo.setItemId(entity.getItemId());
        vo.setStocktakeId(entity.getStocktakeId());
        vo.setAssetId(entity.getAssetId());
        vo.setAssetCode(entity.getAssetCode());
        vo.setAssetName(entity.getAssetName());
        vo.setExpectedLocation(entity.getExpectedLocation());
        vo.setActualLocation(entity.getActualLocation());
        vo.setExpectedCustodianId(entity.getExpectedCustodianId());
        vo.setActualCustodianId(entity.getActualCustodianId());
        vo.setCheckResult(entity.getCheckResult());
        vo.setCheckedBy(entity.getCheckedBy());
        vo.setCheckedTime(entity.getCheckedTime());
        vo.setMovementId(entity.getMovementId());
        vo.setRemark(entity.getRemark());
        return vo;
    }

    private AssetStocktakeDetailVO toDetailVO(OaAssetStocktake header, List<OaAssetStocktakeItem> items) {
        AssetStocktakeDetailVO detail = new AssetStocktakeDetailVO();
        detail.setHeader(toStocktakeVO(header));
        List<AssetStocktakeItemVO> itemVOs = new ArrayList<>();
        for (OaAssetStocktakeItem item : items) {
            itemVOs.add(toItemVO(item));
        }
        detail.setItems(itemVOs);
        return detail;
    }
}
