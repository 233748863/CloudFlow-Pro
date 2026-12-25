package com.cloudflow.oa.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.cloudflow.oa.domain.OaAssetCategory;
import com.cloudflow.oa.domain.SysAsset;
import com.cloudflow.oa.domain.SysAssetLog;
import com.cloudflow.oa.domain.vo.AssetDrawerVO;
import com.cloudflow.oa.domain.vo.AssetStatisticsVO;

import java.io.OutputStream;
import java.util.List;

public interface IAssetService extends IService<SysAsset> {

    /**
     * 生成资产二维码
     */
    void generateQrCode(Long assetId, OutputStream outputStream);

    /**
     * 资产领用
     */
    void borrowAsset(Long assetId, Long userId);

    /**
     * 资产归还
     */
    void returnAsset(Long assetId);

    /**
     * 资产送修
     */
    void repairAsset(Long assetId, String remark);

    /**
     * 资产报废
     */
    void scrapAsset(Long assetId, String remark);

    /**
     * 资产统计（按状态、分类、总价值等）
     */
    AssetStatisticsVO getStatistics();

    /**
     * 获取所有分类列表
     */
    List<OaAssetCategory> getAllCategories();

    /**
     * 获取资产变动日志
     */
    List<SysAssetLog> getAssetLogs(Long assetId);

    /**
     * 获取资产详情抽屉聚合视图
     */
    AssetDrawerVO getAssetDrawer(Long assetId);
}
