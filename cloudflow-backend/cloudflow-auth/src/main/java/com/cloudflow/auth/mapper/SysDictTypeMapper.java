package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysDictType;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 字典类型 Mapper
 */
@Mapper
public interface SysDictTypeMapper extends BaseMapper<SysDictType> {

    Page<SysDictType> selectDictTypePage(
            Page<SysDictType> page,
            @Param("dictName") String dictName,
            @Param("dictType") String dictType,
            @Param("status") String status);
}
