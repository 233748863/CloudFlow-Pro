package com.cloudflow.oa.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.datasource.constants.DsConstants;
import com.cloudflow.oa.domain.Visitor;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 访客管理 Mapper 接口
 */
@DS(DsConstants.MASTER)
@Mapper
public interface VisitorMapper extends BaseMapper<Visitor> {

    IPage<Visitor> selectVisitorPage(Page<Visitor> page, @Param("query") Visitor query);

    int bindInstance(@Param("visitorId") Long visitorId,
                     @Param("reservation") String reservation,
                     @Param("instanceId") String instanceId,
                     @Param("updateBy") String updateBy,
                     @Param("updateTime") LocalDateTime updateTime);
}
