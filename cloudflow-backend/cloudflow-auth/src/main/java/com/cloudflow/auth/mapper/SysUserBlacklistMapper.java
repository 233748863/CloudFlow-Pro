package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysUserBlacklist;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

@Mapper
public interface SysUserBlacklistMapper extends BaseMapper<SysUserBlacklist> {

    Page<SysUserBlacklist> selectBlacklistPage(Page<SysUserBlacklist> page,
                                               @Param("keyword") String keyword,
                                               @Param("status") String status);

    long countActiveBan(@Param("userId") Long userId, @Param("now") LocalDateTime now);
}
