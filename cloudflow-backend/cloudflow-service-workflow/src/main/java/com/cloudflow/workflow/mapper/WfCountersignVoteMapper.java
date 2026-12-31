package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfCountersignVote;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfCountersignVoteMapper extends BaseMapper<WfCountersignVote> {
    List<WfCountersignVote> selectByGroupId(@Param("tenantId") Long tenantId, @Param("groupId") String groupId);
    WfCountersignVote selectByGroupAndVoter(@Param("groupId") String groupId, @Param("voterId") Long voterId);
}
