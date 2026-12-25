package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaSupplierScorecard;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface OaSupplierScorecardMapper extends BaseMapper<OaSupplierScorecard> {
    OaSupplierScorecard selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    List<OaSupplierScorecard> selectByPeriod(@Param("tenantId") Long tenantId,
                                             @Param("supplierId") Long supplierId,
                                             @Param("periodType") String periodType,
                                             @Param("periodStart") LocalDate periodStart,
                                             @Param("periodEnd") LocalDate periodEnd);

    IPage<OaSupplierScorecard> selectScorecardPage(Page<OaSupplierScorecard> page,
                                                   @Param("tenantId") Long tenantId,
                                                   @Param("supplierId") Long supplierId);

    long countNewerConfirmed(@Param("tenantId") Long tenantId,
                             @Param("supplierId") Long supplierId,
                             @Param("periodEnd") LocalDate periodEnd);
}
