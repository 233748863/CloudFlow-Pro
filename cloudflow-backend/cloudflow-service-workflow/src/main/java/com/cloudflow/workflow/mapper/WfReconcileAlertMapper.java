package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeDef;
import com.cloudflow.workflow.domain.WfReconcileAlert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

@Mapper
public interface WfReconcileAlertMapper extends BaseMapper<WfReconcileAlert> {

    List<WfReconcileAlert> selectInconsistentRecords(
            @Param("windowDays") int windowDays,
            @Param("businessTypes") Collection<BusinessTypeDef> businessTypes);

    Page<WfReconcileAlert> selectReconcileAlertsPage(Page<WfReconcileAlert> page,
                                                     @Param("tenantId") Long tenantId,
                                                     @Param("bizModule") String bizModule,
                                                     @Param("resolved") Boolean resolved);
}
