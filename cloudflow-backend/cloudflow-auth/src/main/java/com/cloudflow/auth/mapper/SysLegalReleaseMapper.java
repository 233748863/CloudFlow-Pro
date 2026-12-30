package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.auth.domain.SysLegalRelease;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;

@Mapper
public interface SysLegalReleaseMapper extends BaseMapper<SysLegalRelease> {

    SysLegalRelease selectLatestPublished(@Param("tenantId") Long tenantId,
                                          @Param("status") String status,
                                          @Param("today") LocalDate today);

    SysLegalRelease selectPublishedByCode(@Param("tenantId") Long tenantId,
                                          @Param("status") String status,
                                          @Param("today") LocalDate today,
                                          @Param("releaseCode") String releaseCode);
}
