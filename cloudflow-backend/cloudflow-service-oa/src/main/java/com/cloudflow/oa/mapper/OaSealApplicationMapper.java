package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.oa.domain.OaSealApplication;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;

/**
 * 用印申请 Mapper。
 */
@Mapper
public interface OaSealApplicationMapper extends BaseMapper<OaSealApplication> {

    Page<OaSealApplication> selectPageByDataScope(Page<OaSealApplication> page,
                                                  @Param("query") OaSealApplication query,
                                                  @Param("dataScope") DataScope dataScope);

    long countReservationConflict(@Param("currentId") Long currentId,
                                  @Param("sealId") Long sealId,
                                  @Param("statuses") Collection<String> statuses,
                                  @Param("expectedBorrowTime") LocalDateTime expectedBorrowTime,
                                  @Param("expectedReturnTime") LocalDateTime expectedReturnTime);
}
