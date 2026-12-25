package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.WfCountersignVote;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 会签投票记录 Mapper（100% SQL 位于 WfCountersignVoteMapper.xml）。
 */
@Mapper
public interface WfCountersignVoteMapper extends BaseMapper<WfCountersignVote> {

    int countVotedByUser(@Param("countersignId") String countersignId,
                         @Param("voterId") Long voterId,
                         @Param("onlyDecided") boolean onlyDecided);

    int updatePendingVote(@Param("vote") WfCountersignVote vote);

    List<WfCountersignVote> selectByCountersignId(@Param("countersignId") String countersignId);

    WfCountersignVote selectByCountersignAndVoter(@Param("countersignId") String countersignId,
                                                  @Param("voterId") Long voterId);

    WfCountersignVote selectPendingSnapshot(@Param("countersignId") String countersignId,
                                            @Param("taskId") String taskId,
                                            @Param("voterId") Long voterId);

    int markPendingCancelledByTask(@Param("countersignId") String countersignId,
                                   @Param("taskId") String taskId,
                                   @Param("voterId") Long voterId,
                                   @Param("result") String result,
                                   @Param("comment") String comment,
                                   @Param("voteTime") LocalDateTime voteTime);

    int markPendingClosedByCountersign(@Param("countersignId") String countersignId,
                                       @Param("result") String result,
                                       @Param("voteTime") LocalDateTime voteTime);
}
