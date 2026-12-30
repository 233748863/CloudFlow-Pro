package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.SysAnnouncementRead;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SysAnnouncementReadMapper extends BaseMapper<SysAnnouncementRead> {

    List<SysAnnouncementRead> selectByAnnouncementId(@Param("announcementId") Long announcementId,
                                                     @Param("tenantId") Long tenantId);
}
