package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.oa.domain.OaAssetCategory;
import com.cloudflow.oa.domain.OaAssetRepair;
import com.cloudflow.oa.domain.SysAsset;
import com.cloudflow.oa.domain.SysAssetLog;
import com.cloudflow.oa.domain.vo.AssetDepreciationScheduleVO;
import com.cloudflow.oa.domain.vo.AssetDrawerVO;
import com.cloudflow.oa.domain.vo.AssetLogVO;
import com.cloudflow.oa.domain.vo.AssetMaintenancePlanVO;
import com.cloudflow.oa.domain.vo.AssetMaintenanceTaskVO;
import com.cloudflow.oa.domain.vo.AssetMovementVO;
import com.cloudflow.oa.domain.vo.AssetRepairVO;
import com.cloudflow.oa.domain.vo.AssetStatisticsVO;
import com.cloudflow.oa.domain.vo.AssetVO;
import com.cloudflow.oa.mapper.SysAssetLogMapper;
import com.cloudflow.oa.mapper.SysAssetMapper;
import com.cloudflow.oa.service.IAssetService;
import com.cloudflow.oa.util.OaQrCodeUtils;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.OutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AssetServiceImpl extends ServiceImpl<SysAssetMapper, SysAsset> implements IAssetService {

    private final OaAssetRegistryService registry;
    private final OaAssetOperationsService operations;
    private final OaAssetMaintenanceService maintenance;
    private final OaDepreciationService depreciation;
    private final SysAssetLogMapper assetLogMapper;
    private final ObjectMapper objectMapper;

    @Override
    public void generateQrCode(Long assetId, OutputStream outputStream) {
        SysAsset asset = registry.detail(assetId);
        try {
            String content = objectMapper.writeValueAsString(
                    Map.of("id", asset.getAssetId(), "code", asset.getAssetCode(), "name", asset.getName()));
            OaQrCodeUtils.writePng(content, 300, 300, 2, outputStream);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("二维码数据生成失败", exception);
        }
    }

    @Override
    @Audit(name = "资产领用", spel = "#assetId")
    public void borrowAsset(Long assetId, Long userId) {
        operations.directMovement(assetId, "ISSUE", userId, "资产领用");
    }

    @Override
    @Audit(name = "资产归还", spel = "#assetId")
    public void returnAsset(Long assetId) {
        operations.directMovement(assetId, "RETURN", null, "资产归还");
    }

    @Override
    @Audit(name = "资产送修", spel = "#assetId")
    public void repairAsset(Long assetId, String remark) {
        OaAssetRepair repair = new OaAssetRepair();
        repair.setAssetId(assetId);
        repair.setFailureDate(LocalDate.now());
        repair.setFaultDescription(remark == null || remark.isBlank() ? "资产送修" : remark);
        operations.saveRepair(repair);
    }

    @Override
    @Audit(name = "资产报废", highRisk = true, spel = "#assetId")
    public void scrapAsset(Long assetId, String remark) {
        operations.directMovement(assetId, "SCRAP", null, remark == null || remark.isBlank() ? "资产报废" : remark);
    }

    @Override
    public List<OaAssetCategory> getAllCategories() {
        return registry.categories();
    }

    @Override
    public List<SysAssetLog> getAssetLogs(Long assetId) {
        registry.detail(assetId);
        return assetLogMapper.selectByRef(OaRecordSupport.tenantId(), assetId, "1");
    }

    @Override
    public AssetDrawerVO getAssetDrawer(Long assetId) {
        SysAsset asset = registry.detail(assetId);
        AssetDrawerVO drawer = new AssetDrawerVO();
        drawer.setAsset(AssetVO.from(asset));
        drawer.setMovements(operations.movements(assetId).stream().map(row -> {
            AssetMovementVO vo = AssetMovementVO.from(row);
            vo.setAssetName(asset.getName());
            return vo;
        }).toList());
        drawer.setRepairs(operations.repairs(assetId).stream().map(AssetRepairVO::from).toList());
        drawer.setMaintenancePlans(maintenance.plans(assetId).stream().map(AssetMaintenancePlanVO::from).toList());
        drawer.setMaintenanceTasks(maintenance.tasks(assetId).stream().map(AssetMaintenanceTaskVO::from).toList());
        drawer.setDepreciationSchedules(
                depreciation.schedules(assetId).stream().map(row -> {
                    AssetDepreciationScheduleVO vo = AssetDepreciationScheduleVO.from(row);
                    vo.setAssetName(asset.getName());
                    return vo;
                }).toList());
        drawer.setLogs(assetLogMapper.selectByRef(OaRecordSupport.tenantId(), assetId, "1")
                .stream().map(AssetLogVO::from).toList());
        return drawer;
    }

    @Override
    public AssetStatisticsVO getStatistics() {
        List<SysAsset> assets = list(new LambdaQueryWrapper<SysAsset>()
                .eq(SysAsset::getTenantId, OaRecordSupport.tenantId())
                .eq(SysAsset::getDeleted, 0));
        Map<Long, String> categories = registry.categories().stream()
                .collect(Collectors.toMap(OaAssetCategory::getCategoryId, OaAssetCategory::getCategoryName));
        AssetStatisticsVO stats = new AssetStatisticsVO();
        stats.setTotal(assets.size());
        Map<String, Long> states = new LinkedHashMap<>();
        states.put("idle", assets.stream().filter(asset -> "IDLE".equals(asset.getStatus())).count());
        states.put("inUse", assets.stream().filter(asset -> "IN_USE".equals(asset.getStatus())).count());
        states.put("repair", assets.stream().filter(asset -> "MAINTENANCE".equals(asset.getStatus())).count());
        states.put("scrapped", assets.stream().filter(asset -> "SCRAPPED".equals(asset.getStatus())).count());
        stats.setStatusCount(states);
        stats.setCategoryCount(assets.stream()
                .collect(Collectors.groupingBy(
                        asset -> categories.getOrDefault(asset.getCategoryId(), "未分类"),
                        Collectors.counting())));
        stats.setTotalValue(assets.stream()
                .filter(asset -> !Set.of("SCRAPPED", "DISPOSED").contains(asset.getStatus()))
                .map(asset -> OaRecordSupport.zero(asset.getPurchaseAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        stats.setCategoryValue(assets.stream()
                .collect(Collectors.groupingBy(
                        asset -> categories.getOrDefault(asset.getCategoryId(), "未分类"),
                        Collectors.reducing(BigDecimal.ZERO,
                                asset -> OaRecordSupport.zero(asset.getPurchaseAmount()),
                                BigDecimal::add))));
        stats.setNetBookValue(assets.stream()
                .map(asset -> OaRecordSupport.zero(asset.getNetBookValue()))
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        stats.setAccumulatedDepreciation(assets.stream()
                .map(asset -> OaRecordSupport.zero(asset.getAccumulatedDepreciation()))
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        return stats;
    }
}
