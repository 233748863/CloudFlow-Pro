package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaExpenseStandard;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OaExpenseStandardMapper extends BaseMapper<OaExpenseStandard> {

    Page<OaExpenseStandard> selectStandardPage(Page<OaExpenseStandard> page,
                                               @Param("keyword") String keyword,
                                               @Param("positionLevel") String positionLevel,
                                               @Param("category") String category,
                                               @Param("city") String city,
                                               @Param("status") String status);

    List<OaExpenseStandard> selectActiveList();

    int softDeleteByVersion(@Param("standardId") Long standardId,
                            @Param("tenantId") Long tenantId,
                            @Param("version") Integer version,
                            @Param("nextVersion") Integer nextVersion,
                            @Param("updateBy") String updateBy,
                            @Param("updateTime") LocalDateTime updateTime);
}
