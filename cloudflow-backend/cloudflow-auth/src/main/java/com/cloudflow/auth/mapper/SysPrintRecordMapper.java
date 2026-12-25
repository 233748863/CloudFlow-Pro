package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysPrintRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SysPrintRecordMapper extends BaseMapper<SysPrintRecord> {

    Page<SysPrintRecord> selectRecordPage(
            Page<SysPrintRecord> page,
            @Param("tenantId") Long tenantId,
            @Param("bizType") String bizType,
            @Param("bizId") String bizId,
            @Param("operatorId") Long operatorId);
}
