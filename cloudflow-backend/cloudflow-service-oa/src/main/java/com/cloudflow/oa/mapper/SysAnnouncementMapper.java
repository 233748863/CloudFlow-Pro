package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.SysAnnouncement;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Mapper
public interface SysAnnouncementMapper extends BaseMapper<SysAnnouncement> {

    List<SysAnnouncement> getMyAnnouncements(@Param("userId") Long userId,
                                             @Param("deptId") String deptId,
                                             @Param("roleIds") Set<String> roleIds);

    List<SysAnnouncement> selectPublicAnnouncements(@Param("now") LocalDateTime now,
                                                    @Param("limit") int limit);

    Page<SysAnnouncement> selectManagePage(Page<SysAnnouncement> page,
                                           @Param("title") String title,
                                           @Param("type") String type,
                                           @Param("status") String status);

    List<Map<String, Object>> selectExpectedReaders(@Param("tenantId") Long tenantId,
                                                    @Param("scopeType") String scopeType,
                                                    @Param("scopeValues") List<String> scopeValues);
}
