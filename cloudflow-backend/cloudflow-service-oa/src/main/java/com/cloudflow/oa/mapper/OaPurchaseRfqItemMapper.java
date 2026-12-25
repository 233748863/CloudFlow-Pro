package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaPurchaseRfqItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OaPurchaseRfqItemMapper extends BaseMapper<OaPurchaseRfqItem> {
    OaPurchaseRfqItem selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    List<OaPurchaseRfqItem> selectActiveByRfqId(@Param("tenantId") Long tenantId, @Param("rfqId") Long rfqId);
}
