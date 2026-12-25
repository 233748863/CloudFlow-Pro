package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.domain.CrmCompetitor;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CrmCompetitorMapper extends BaseMapper<CrmCompetitor> {
    List<CrmCompetitor> selectCompetitorList(@Param("tenantId") Long tenantId, @Param("status") String status, @Param("keyword") String keyword);
}
