package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.SysAssetLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 资产变动日志 Mapper 接口
 */
@Mapper
public interface SysAssetLogMapper extends BaseMapper<SysAssetLog> {

    List<SysAssetLog> selectByRef(@Param("tenantId") Long tenantId,
                                  @Param("refId") Long refId,
                                  @Param("refType") String refType);
}
