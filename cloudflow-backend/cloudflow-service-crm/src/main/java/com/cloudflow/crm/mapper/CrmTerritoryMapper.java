package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.domain.CrmTerritory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CrmTerritoryMapper extends BaseMapper<CrmTerritory> {
    List<CrmTerritory> lockTree();

    List<CrmTerritory> selectByLevelPathPrefix(@Param("levelPathPrefix") String levelPathPrefix);
}
