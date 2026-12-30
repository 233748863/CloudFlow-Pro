package com.cloudflow.oa.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.cloudflow.oa.domain.VehicleExpense;
import com.cloudflow.oa.domain.vo.VehicleExpenseStatsVO;
import com.cloudflow.oa.domain.vo.VehicleExpenseVO;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;

/**
 * 车辆费用服务接口
 */
public interface IVehicleExpenseService extends IService<VehicleExpense> {

    /**
     * 分页查询费用
     */
    PageResult<VehicleExpenseVO> queryPage(VehicleExpense expense, PageQuery pageQuery, String startDate, String endDate);

    /**
     * 统计费用 (按车辆、类型等)
     */
    VehicleExpenseStatsVO getExpenseStats(String startDate, String endDate);

    java.util.List<VehicleExpenseVO> listRecentByVehicleId(Long vehicleId, Integer limit);
}
