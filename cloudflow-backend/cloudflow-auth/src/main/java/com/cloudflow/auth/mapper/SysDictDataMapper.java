package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.auth.domain.SysDictData;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 字典数据 Mapper
 */
@Mapper
public interface SysDictDataMapper extends BaseMapper<SysDictData> {

    List<SysDictData> selectByDictTypeForAdmin(@Param("dictType") String dictType);

    List<SysDictData> selectActiveByDictType(@Param("dictType") String dictType);

    List<SysDictData> selectAllActiveOrderByTypeAndSort();

    Long countDictReferences(@Param("tableName") String tableName,
                             @Param("columnName") String columnName,
                             @Param("dictValue") String dictValue);
}
