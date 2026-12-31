package com.cloudflow.workflow.mapper;

import com.cloudflow.workflow.domain.vo.inner.InnerContractModels;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface InnerWorkflowQueryMapper {
    InnerContractModels.DefinitionVO selectLatestDefinition(@Param("tenantId") Long tenantId,
                                                            @Param("processKey") String processKey);
    InnerContractModels.InstanceVO selectInstance(@Param("req") InnerContractModels.InstanceCheckReq req);
    List<InnerContractModels.InstanceVO> selectInstancesByIds(@Param("tenantId") Long tenantId,
                                                              @Param("instanceIds") List<String> instanceIds);
    int countMatchingDecision(@Param("req") InnerContractModels.DecisionCheckReq req);
    InnerContractModels.TaskBusinessVO findTaskBusiness(@Param("req") InnerContractModels.TaskBusinessReq req);
}
