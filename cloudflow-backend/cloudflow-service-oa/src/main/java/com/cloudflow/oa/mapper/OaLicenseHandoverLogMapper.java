package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaLicenseHandoverLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 证照交接日志 Mapper。
 */
@Mapper
public interface OaLicenseHandoverLogMapper extends BaseMapper<OaLicenseHandoverLog> {

    List<OaLicenseHandoverLog> selectByBorrowId(@Param("borrowId") Long borrowId);
}
