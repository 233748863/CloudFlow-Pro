package com.cloudflow.oa.domain.vo;

import lombok.Data;

import java.util.List;

/**
 * 资产详情抽屉聚合视图对象（单次请求返回完整生命周期数据）
 */
@Data
public class AssetDrawerVO {

    private AssetVO asset;
    private List<AssetMovementVO> movements;
    private List<AssetRepairVO> repairs;
    private List<AssetMaintenancePlanVO> maintenancePlans;
    private List<AssetMaintenanceTaskVO> maintenanceTasks;
    private List<AssetDepreciationScheduleVO> depreciationSchedules;
    private List<AssetLogVO> logs;

    public List<AssetDepreciationScheduleVO> getDepreciations() {
        return depreciationSchedules;
    }
}
