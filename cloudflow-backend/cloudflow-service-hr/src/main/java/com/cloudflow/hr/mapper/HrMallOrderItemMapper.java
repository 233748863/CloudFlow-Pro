package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrMallOrderItem;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrMallOrderItemMapper extends BaseMapper<HrMallOrderItem> {

    List<HrMallOrderItem> selectByOrderId(@Param("tenantId") Long tenantId,
                                          @Param("orderId") Long orderId);
}
