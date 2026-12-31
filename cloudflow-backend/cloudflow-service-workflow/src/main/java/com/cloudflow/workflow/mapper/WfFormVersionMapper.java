package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.entity.WfFormVersion;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WfFormVersionMapper extends BaseMapper<WfFormVersion> {
    WfFormVersion selectByFormAndVersion(@Param("tenantId") Long tenantId,
                                         @Param("formId") String formId,
                                         @Param("versionNo") Integer versionNo);
    WfFormVersion selectLatestByFormId(@Param("tenantId") Long tenantId, @Param("formId") String formId);
    List<WfFormVersion> selectVersionsByFormId(@Param("tenantId") Long tenantId, @Param("formId") String formId);
}
