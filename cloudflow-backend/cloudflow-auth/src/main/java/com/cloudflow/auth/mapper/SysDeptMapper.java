package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.auth.domain.SysDept;
import com.cloudflow.auth.domain.vo.SysDeptTreeVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SysDeptMapper extends BaseMapper<SysDept> {

    List<SysDeptTreeVO> selectDeptTreeRows(@Param("tenantId") Long tenantId);

    List<Long> selectSubtreeDeptIds(@Param("deptId") Long deptId, @Param("tenantId") Long tenantId);
}
