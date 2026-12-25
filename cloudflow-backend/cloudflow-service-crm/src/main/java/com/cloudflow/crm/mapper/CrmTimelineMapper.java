package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.crm.domain.vo.CrmTimelineItemVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface CrmTimelineMapper {
    Page<CrmTimelineItemVO> selectCustomerTimelinePage(Page<CrmTimelineItemVO> page,
            @Param("customerId") Long customerId,
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId,
            @Param("type") String type,
            @Param("emailBizTypes") List<String> emailBizTypes,
            @Param("dataScope") DataScope dataScope);
}
