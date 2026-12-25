package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.WfAgentSetting;
import com.cloudflow.workflow.domain.WfTask;
import com.cloudflow.workflow.domain.WfTaskDelegation;
import com.cloudflow.workflow.domain.WfTaskHistory;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 代理设置 Mapper（100% SQL 位于 WfAgentSettingMapper.xml，零跨库查 sys_user）。
 */
@Mapper
public interface WfAgentSettingMapper extends BaseMapper<WfAgentSetting> {

    List<WfAgentSetting> selectPrincipalForUpdate(@Param("tenantId") Long tenantId,
                                                  @Param("userId") Long userId);

    List<WfTask> selectPrincipalTasksForUpdate(@Param("tenantId") Long tenantId,
                                               @Param("userId") Long userId);

    WfAgentSetting selectCurrentSetting(@Param("tenantId") Long tenantId,
                                        @Param("settingId") String settingId);

    WfTaskDelegation selectCurrentRelation(@Param("tenantId") Long tenantId,
                                           @Param("taskId") String taskId,
                                           @Param("settingId") String settingId);

    List<WfTaskHistory> selectCurrentReturns(@Param("tenantId") Long tenantId,
                                             @Param("taskId") String taskId);

    List<Long> selectRefreshPrincipals(@Param("tenantId") Long tenantId,
                                       @Param("afterUserId") Long afterUserId,
                                       @Param("limit") int limit);

    long countMine(@Param("tenantId") Long tenantId,
                   @Param("principalUserId") Long principalUserId,
                   @Param("status") String status);

    List<WfAgentSetting> selectMinePage(@Param("tenantId") Long tenantId,
                                        @Param("principalUserId") Long principalUserId,
                                        @Param("status") String status,
                                        @Param("offset") long offset,
                                        @Param("limit") long limit);
}
