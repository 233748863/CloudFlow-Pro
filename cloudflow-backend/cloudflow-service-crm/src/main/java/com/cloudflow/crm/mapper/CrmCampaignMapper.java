package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.domain.CrmCampaign;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CrmCampaignMapper extends BaseMapper<CrmCampaign> {
    com.baomidou.mybatisplus.extension.plugins.pagination.Page<CrmCampaign> selectPageByDataScope(com.baomidou.mybatisplus.extension.plugins.pagination.Page<CrmCampaign> page,
            @org.apache.ibatis.annotations.Param("query") CrmCampaign query, @org.apache.ibatis.annotations.Param("dataScope") com.cloudflow.common.datascope.DataScope dataScope);
    CrmCampaign selectAccessible(@org.apache.ibatis.annotations.Param("id") Long id, @org.apache.ibatis.annotations.Param("dataScope") com.cloudflow.common.datascope.DataScope dataScope);
    CrmCampaign lockById(@org.apache.ibatis.annotations.Param("id") Long id);
    int refreshWonCount(@org.apache.ibatis.annotations.Param("id") Long id, @org.apache.ibatis.annotations.Param("tenantId") Long tenantId,
            @org.apache.ibatis.annotations.Param("start") java.time.LocalDateTime start, @org.apache.ibatis.annotations.Param("end") java.time.LocalDateTime end,
            @org.apache.ibatis.annotations.Param("version") Integer version, @org.apache.ibatis.annotations.Param("actor") String actor,
            @org.apache.ibatis.annotations.Param("now") java.time.LocalDateTime now);
    int updateEmailStatistics(@Param("campaignId") Long campaignId,
                              @Param("version") Integer version,
                              @Param("sentCount") int sentCount,
                              @Param("deliveredCount") int deliveredCount,
                              @Param("openedCount") int openedCount,
                              @Param("clickedCount") int clickedCount,
                              @Param("bouncedCount") int bouncedCount,
                              @Param("unsubscribedCount") int unsubscribedCount,
                              @Param("openRate") BigDecimal openRate,
                              @Param("clickRate") BigDecimal clickRate,
                              @Param("bounceRate") BigDecimal bounceRate,
                              @Param("unsubscribeRate") BigDecimal unsubscribeRate,
                              @Param("updateBy") String updateBy,
                              @Param("updateTime") LocalDateTime updateTime);
    List<Long> selectActiveCampaignIds();

    int updateAttributionStats(@Param("campaignId") Long campaignId,
                               @Param("version") Integer version,
                               @Param("leadCreatedCount") int leadCreatedCount,
                               @Param("opportunityCreatedCount") int opportunityCreatedCount,
                               @Param("wonOpportunityCount") int wonOpportunityCount,
                               @Param("revenue") BigDecimal revenue,
                               @Param("roi") BigDecimal roi,
                               @Param("updateBy") String updateBy,
                               @Param("updateTime") LocalDateTime updateTime);

    List<CrmCampaign> selectNonCancelled();
}
