package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.crm.domain.CrmLostReason;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CrmLostReasonMapper extends BaseMapper<CrmLostReason> {
    List<CrmLostReason> selectReasonList(@Param("tenantId") Long tenantId, @Param("status") String status);

    Page<CrmLostReason> selectReasonPage(Page<CrmLostReason> page);

    List<CrmLostReason> selectAllActive();
}
