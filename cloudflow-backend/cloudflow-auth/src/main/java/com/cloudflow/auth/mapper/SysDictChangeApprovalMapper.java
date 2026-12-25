package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.auth.domain.SysDictChangeApproval;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SysDictChangeApprovalMapper extends BaseMapper<SysDictChangeApproval> {

    List<SysDictChangeApproval> selectByDictTypeAndTenant(@Param("dictType") String dictType, @Param("tenantId") Long tenantId);

    int claimApprovalStatus(@Param("approvalId") Long approvalId,
                            @Param("tenantId") Long tenantId,
                            @Param("instanceId") String instanceId,
                            @Param("nextStatus") String nextStatus,
                            @Param("approvalComment") String approvalComment,
                            @Param("updateBy") String updateBy,
                            @Param("updateTime") LocalDateTime updateTime);

    int finishClaimedApprovalStatus(@Param("approvalId") Long approvalId,
                                    @Param("tenantId") Long tenantId,
                                    @Param("instanceId") String instanceId,
                                    @Param("status") String status,
                                    @Param("approvalComment") String approvalComment,
                                    @Param("updateBy") String updateBy,
                                    @Param("updateTime") LocalDateTime updateTime);
}
