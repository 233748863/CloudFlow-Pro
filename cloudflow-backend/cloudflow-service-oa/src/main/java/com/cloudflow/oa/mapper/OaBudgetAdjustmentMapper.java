package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.oa.domain.OaBudgetAdjustment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

@Mapper
public interface OaBudgetAdjustmentMapper extends BaseMapper<OaBudgetAdjustment> {

    Page<OaBudgetAdjustment> selectPageByDataScope(Page<OaBudgetAdjustment> page,
                                                   @Param("query") OaBudgetAdjustment query,
                                                   @Param("dataScope") DataScope dataScope);

    int bindInstance(@Param("adjustmentId") Long adjustmentId,
                     @Param("reservation") String reservation,
                     @Param("instanceId") String instanceId,
                     @Param("updateTime") LocalDateTime updateTime);

    int updateStatusByInstance(@Param("adjustmentId") Long adjustmentId,
                               @Param("instanceId") String instanceId,
                               @Param("status") String status,
                               @Param("updateBy") String updateBy,
                               @Param("updateTime") LocalDateTime updateTime);
}
