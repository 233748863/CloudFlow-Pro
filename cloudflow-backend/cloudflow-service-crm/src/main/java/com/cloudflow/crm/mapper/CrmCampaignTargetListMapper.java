package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.domain.CrmCampaignTargetList;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CrmCampaignTargetListMapper extends BaseMapper<CrmCampaignTargetList> {
    List<CrmCampaignTargetList> selectByCampaignId(@Param("campaignId") Long campaignId);
    int deactivateChildren(@Param("parentId") Long parentId);
    int upsert(@Param("entity") CrmCampaignTargetList entity);

    long countByListId(@Param("listId") Long listId);
}
