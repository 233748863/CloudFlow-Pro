package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaSupplierScoreCriteria;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OaSupplierScoreCriteriaMapper extends BaseMapper<OaSupplierScoreCriteria> {
    OaSupplierScoreCriteria selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);
    List<OaSupplierScoreCriteria> selectHistoryForUpdate(@Param("scorecardId") Long scorecardId, @Param("tenantId") Long tenantId);
    int restoreDraftCriterion(@Param("item") OaSupplierScoreCriteria item);
    List<OaSupplierScoreCriteria> selectActiveByScorecardId(@Param("tenantId") Long tenantId, @Param("scorecardId") Long scorecardId);
    int softDeleteCriterion(@Param("criteriaId") Long criteriaId,
                            @Param("tenantId") Long tenantId,
                            @Param("scorecardId") Long scorecardId,
                            @Param("updateBy") String updateBy,
                            @Param("updateTime") LocalDateTime updateTime);
}
