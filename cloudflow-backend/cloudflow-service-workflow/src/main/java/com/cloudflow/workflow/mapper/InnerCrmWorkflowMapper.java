package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.cloudflow.workflow.domain.vo.crm.InnerCrmWfDefinitionVO;
import com.cloudflow.workflow.domain.vo.crm.InnerCrmWfHistoryVO;
import com.cloudflow.workflow.domain.vo.crm.InnerCrmWfInstanceVO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 供 CRM 内部调用的工作流只读查询 Mapper（100% SQL 定义于 XML）。
 */
@Mapper
@InterceptorIgnore(tenantLine = "true")
public interface InnerCrmWorkflowMapper {

    InnerCrmWfDefinitionVO selectLatestPublishedDefinitionByKey(
            @Param("tenantId") Long tenantId,
            @Param("defKey") String defKey);

    InnerCrmWfDefinitionVO selectDefinitionById(
            @Param("tenantId") Long tenantId,
            @Param("definitionId") String definitionId);

    InnerCrmWfInstanceVO selectInstanceById(
            @Param("tenantId") Long tenantId,
            @Param("instanceId") String instanceId);

    List<InnerCrmWfHistoryVO> selectInstanceHistories(
            @Param("tenantId") Long tenantId,
            @Param("instanceId") String instanceId);
}
