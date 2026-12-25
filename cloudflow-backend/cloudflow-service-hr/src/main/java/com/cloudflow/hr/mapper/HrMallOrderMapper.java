package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrMallOrder;
import org.apache.ibatis.annotations.Param;

public interface HrMallOrderMapper extends BaseMapper<HrMallOrder> {

    IPage<HrMallOrder> selectOrderPage(Page<HrMallOrder> page,
                                       @Param("tenantId") Long tenantId,
                                       @Param("orderNo") String orderNo,
                                       @Param("employeeId") Long employeeId,
                                       @Param("status") String status);
}
