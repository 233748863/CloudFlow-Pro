package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaSealRenewal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;

/**
 * 印章续期申请 Mapper。
 */
@Mapper
public interface OaSealRenewalMapper extends BaseMapper<OaSealRenewal> {

    Integer getTodayRenewalMaxSeq();

    long countPendingRenewal(@Param("currentId") Long currentId,
                             @Param("sealId") Long sealId,
                             @Param("statuses") Collection<String> statuses);

    int bindInstance(@Param("id") Long id,
                     @Param("reservation") String reservation,
                     @Param("instanceId") String instanceId,
                     @Param("updateBy") String updateBy,
                     @Param("updateTime") LocalDateTime updateTime);

    Page<OaSealRenewal> selectRenewalPage(Page<OaSealRenewal> page,
                                          @Param("sealId") Long sealId,
                                          @Param("applicantId") Long applicantId,
                                          @Param("status") String status,
                                          @Param("renewalNo") String renewalNo,
                                          @Param("sealName") String sealName);

    int approveByInstanceAndStatuses(@Param("id") Long id,
                                     @Param("instanceId") String instanceId,
                                     @Param("approvingStatuses") Collection<String> approvingStatuses,
                                     @Param("targetStatus") String targetStatus,
                                     @Param("updateBy") String updateBy,
                                     @Param("updateTime") LocalDateTime updateTime);

    int rejectByInstance(@Param("id") Long id,
                         @Param("instanceId") String instanceId,
                         @Param("targetStatus") String targetStatus,
                         @Param("updateBy") String updateBy,
                         @Param("updateTime") LocalDateTime updateTime);
}
