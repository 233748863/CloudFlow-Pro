package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.auth.domain.SysDictVersion;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SysDictVersionMapper extends BaseMapper<SysDictVersion> {

    List<SysDictVersion> selectByDictType(@Param("dictType") String dictType, @Param("tenantId") Long tenantId);

    Integer selectMaxVersionNo(@Param("dictType") String dictType, @Param("tenantId") Long tenantId);
}
