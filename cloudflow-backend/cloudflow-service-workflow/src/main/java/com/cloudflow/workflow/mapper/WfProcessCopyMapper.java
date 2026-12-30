package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.workflow.domain.WfProcessCopy;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 流程抄送记录 Mapper（100% SQL 位于 WfProcessCopyMapper.xml）。
 */
@Mapper
public interface WfProcessCopyMapper extends BaseMapper<WfProcessCopy> {

    int countByInstanceAndUser(@Param("tenantId") Long tenantId,
                               @Param("instanceId") String instanceId,
                               @Param("userId") Long userId);

    int countUnreadByUser(@Param("tenantId") Long tenantId,
                          @Param("userId") Long userId);

    int countByUserFilter(@Param("tenantId") Long tenantId,
                          @Param("userId") Long userId,
                          @Param("isRead") Integer isRead,
                          @Param("title") String title);

    List<WfProcessCopy> selectPageByUserFilter(@Param("tenantId") Long tenantId,
                                               @Param("userId") Long userId,
                                               @Param("isRead") Integer isRead,
                                               @Param("title") String title,
                                               @Param("offset") long offset,
                                               @Param("limit") long limit);

    int markAllReadByUser(@Param("tenantId") Long tenantId,
                          @Param("userId") Long userId,
                          @Param("readTime") LocalDateTime readTime);

    int markReadById(@Param("tenantId") Long tenantId,
                     @Param("id") Long id,
                     @Param("userId") Long userId,
                     @Param("readTime") LocalDateTime readTime);

    List<WfProcessCopy> selectByInstance(@Param("tenantId") Long tenantId,
                                         @Param("instanceId") String instanceId);

    List<WfProcessCopy> selectByInstanceAndUserDesc(@Param("tenantId") Long tenantId,
                                                    @Param("instanceId") String instanceId,
                                                    @Param("userId") Long userId);

    Page<WfProcessCopy> selectMyCopyPage(Page<WfProcessCopy> page,
                                         @Param("userId") Long userId,
                                         @Param("tenantId") Long tenantId,
                                         @Param("keyword") String keyword,
                                         @Param("isRead") Integer isRead,
                                         @Param("processDefKey") String processDefKey);

    int batchMarkReadByIds(@Param("copyIds") Collection<Long> copyIds,
                           @Param("userId") Long userId,
                           @Param("tenantId") Long tenantId,
                           @Param("readTime") LocalDateTime readTime);
}
