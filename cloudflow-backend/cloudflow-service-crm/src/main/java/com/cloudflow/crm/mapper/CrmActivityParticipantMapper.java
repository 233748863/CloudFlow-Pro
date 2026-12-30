package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.domain.CrmActivityParticipant;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface CrmActivityParticipantMapper extends BaseMapper<CrmActivityParticipant> {
    List<CrmActivityParticipant> lockActiveByActivity(@Param("activityId") Long activityId);
    List<CrmActivityParticipant> selectByActivityId(@Param("activityId") Long activityId);
    List<CrmActivityParticipant> selectActiveUserParticipantsByActivityId(@Param("activityId") Long activityId);
    int updateAcceptanceStatus(@Param("participantId") Long participantId,
                               @Param("acceptanceStatus") String acceptanceStatus,
                               @Param("responseTime") LocalDateTime responseTime);
    int deactivateByActivity(@Param("activityId") Long activityId);
    int upsertParticipant(@Param("participant") CrmActivityParticipant participant);
    long countActiveUserParticipant(@Param("tenantId") Long tenantId,
                                    @Param("activityId") Long activityId,
                                    @Param("participantRefId") Long participantRefId);
}
