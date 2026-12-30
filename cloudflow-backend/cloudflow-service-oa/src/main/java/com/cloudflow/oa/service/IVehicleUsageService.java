package com.cloudflow.oa.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.oa.domain.VehicleUsage;
import com.cloudflow.oa.domain.dto.VehicleDispatchDTO;
import com.cloudflow.oa.domain.vo.VehicleUsageVO;

/**
 * 用车申请服务接口（唯一走工作流审批，移除绕过工作流的直接审批后门）
 */
public interface IVehicleUsageService extends IService<VehicleUsage> {

    PageResult<VehicleUsageVO> queryPage(VehicleUsage usage, PageQuery pageQuery);

    R<Void> submitUsage(VehicleUsage usage);

    VehicleUsageVO getUsageDetail(Long usageId);

    R<Void> dispatchVehicle(Long usageId, VehicleDispatchDTO dto);

    R<Void> returnVehicle(Long usageId, double endMileage, String remark, String returnLocation);

    R<Void> cancelUsage(Long usageId);
}
