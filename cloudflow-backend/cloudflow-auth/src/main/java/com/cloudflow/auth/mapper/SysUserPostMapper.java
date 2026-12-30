package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.auth.domain.SysUserPost;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

/**
 * 用户与岗位关联表 数据层
 */
@Mapper
public interface SysUserPostMapper extends BaseMapper<SysUserPost> {

    List<SysUserPost> selectByUserIds(@Param("userIds") Collection<Long> userIds);

    int deleteByUserId(@Param("userId") Long userId);
}
