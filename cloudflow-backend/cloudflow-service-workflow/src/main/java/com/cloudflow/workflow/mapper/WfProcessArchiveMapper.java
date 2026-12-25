package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.workflow.domain.WfProcessArchive;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 流程归档 Mapper（100% SQL 位于 WfProcessArchiveMapper.xml）。
 */
@Mapper
public interface WfProcessArchiveMapper extends BaseMapper<WfProcessArchive> {

    Page<WfProcessArchive> selectArchivedPage(Page<WfProcessArchive> page,
                                              @Param("tenantId") Long tenantId,
                                              @Param("keyword") String keyword,
                                              @Param("archivedAfter") LocalDateTime archivedAfter,
                                              @Param("archivedBefore") LocalDateTime archivedBefore);

    int deleteByWorkflowId(@Param("workflowId") String workflowId);
}
