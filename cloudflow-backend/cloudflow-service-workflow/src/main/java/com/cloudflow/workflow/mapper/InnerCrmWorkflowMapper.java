package com.cloudflow.workflow.mapper;

import com.cloudflow.workflow.domain.vo.inner.InnerContractModels;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface InnerCrmWorkflowMapper {
    InnerContractModels.CrmDefinitionVO selectLatestPublishedDefinitionByKey(@Param("tenantId") Long tenantId,
                                                                             @Param("defKey") String defKey);
    InnerContractModels.CrmDefinitionVO selectDefinitionById(@Param("tenantId") Long tenantId,
                                                             @Param("definitionId") String definitionId);
    InnerContractModels.CrmInstanceVO selectInstanceById(@Param("tenantId") Long tenantId,
                                                         @Param("instanceId") String instanceId);
    List<InnerContractModels.CrmHistoryVO> selectInstanceHistories(@Param("tenantId") Long tenantId,
                                                                   @Param("instanceId") String instanceId);
}
