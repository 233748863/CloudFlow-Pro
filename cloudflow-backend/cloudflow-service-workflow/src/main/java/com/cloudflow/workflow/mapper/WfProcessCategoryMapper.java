package com.cloudflow.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.workflow.domain.WfProcessCategory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 流程分类 Mapper 接口
 *
 * @author CloudFlow
 */
@Mapper
public interface WfProcessCategoryMapper extends BaseMapper<WfProcessCategory> {

    List<WfProcessCategory> selectOrdered(@Param("tenantId") Long tenantId,
                                          @Param("status") String status);

    long countByParentId(@Param("parentId") Long parentId,
                         @Param("tenantId") Long tenantId);

    long countByCategoryCode(@Param("categoryCode") String categoryCode,
                             @Param("excludeCategoryId") Long excludeCategoryId,
                             @Param("tenantId") Long tenantId);
}
