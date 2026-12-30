package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.SysSupplier;
import com.cloudflow.oa.domain.vo.SupplierContractSummaryVO;
import com.cloudflow.oa.domain.vo.SupplierRfqSummaryVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 供应商 Mapper。
 */
@Mapper
public interface SysSupplierMapper extends BaseMapper<SysSupplier> {

    SysSupplier selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    long countReferences(@Param("id") Long id, @Param("tenantId") Long tenantId);

    long countByCategoryId(@Param("tenantId") Long tenantId, @Param("categoryId") Long categoryId);

    IPage<SysSupplier> selectSupplierPage(Page<SysSupplier> page,
                                          @Param("tenantId") Long tenantId,
                                          @Param("query") SysSupplier query);

    List<SupplierRfqSummaryVO> selectRecentRfqSummaries(@Param("supplierId") Long supplierId,
                                                        @Param("tenantId") Long tenantId,
                                                        @Param("limit") int limit);

    List<SupplierContractSummaryVO> selectRecentContractSummaries(@Param("supplierId") Long supplierId,
                                                                  @Param("tenantId") Long tenantId,
                                                                  @Param("limit") int limit);

    int clearInstanceId(@Param("supplierId") Long supplierId,
                        @Param("tenantId") Long tenantId,
                        @Param("instanceId") String instanceId,
                        @Param("updateTime") LocalDateTime updateTime,
                        @Param("updateBy") String updateBy);

    int updateQualificationExpireDate(@Param("supplierId") Long supplierId,
                                      @Param("qualificationExpireDate") LocalDate qualificationExpireDate);

    int softDeleteWithVersion(@Param("supplierId") Long supplierId,
                              @Param("tenantId") Long tenantId,
                              @Param("version") Integer version,
                              @Param("updateBy") String updateBy,
                              @Param("updateTime") LocalDateTime updateTime);
}
