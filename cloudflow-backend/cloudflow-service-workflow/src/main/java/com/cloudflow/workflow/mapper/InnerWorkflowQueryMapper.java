package com.cloudflow.workflow.mapper;

import com.cloudflow.workflow.domain.vo.InnerWorkflowQueryModels;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface InnerWorkflowQueryMapper {

    InnerWorkflowQueryModels.DefinitionVO selectLatestDefinition(@Param("tenantId") Long tenantId,
                                                                 @Param("processKey") String processKey);

    InnerWorkflowQueryModels.InstanceVO selectInstance(@Param("req") InnerWorkflowQueryModels.InstanceCheckReq req);

    List<InnerWorkflowQueryModels.InstanceVO> selectInstancesByIds(@Param("tenantId") Long tenantId,
                                                                   @Param("instanceIds") List<String> instanceIds);

    int countMatchingDecision(@Param("req") InnerWorkflowQueryModels.DecisionCheckReq req);

    InnerWorkflowQueryModels.TaskBusinessVO findTaskBusiness(@Param("req") InnerWorkflowQueryModels.TaskBusinessReq req);
}
