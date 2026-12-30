package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.datascope.DataScope;
import com.cloudflow.oa.domain.OaLicenseBorrow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 证照借用申请 Mapper。
 */
@Mapper
public interface OaLicenseBorrowMapper extends BaseMapper<OaLicenseBorrow> {

    Page<OaLicenseBorrow> selectPageByDataScope(Page<OaLicenseBorrow> page,
                                                @Param("query") OaLicenseBorrow query,
                                                @Param("dataScope") DataScope dataScope);

    long countReservationConflict(@Param("currentId") Long currentId,
                                  @Param("licenseId") Long licenseId,
                                  @Param("statuses") Collection<String> statuses,
                                  @Param("expectedBorrowTime") LocalDateTime expectedBorrowTime,
                                  @Param("expectedReturnTime") LocalDateTime expectedReturnTime);

    int bindInstance(@Param("id") Long id,
                     @Param("reservation") String reservation,
                     @Param("instanceId") String instanceId,
                     @Param("updateBy") String updateBy,
                     @Param("updateTime") LocalDateTime updateTime);

    int updateStatusByInstance(@Param("id") Long id,
                               @Param("instanceId") String instanceId,
                               @Param("status") String status,
                               @Param("updateBy") String updateBy,
                               @Param("updateTime") LocalDateTime updateTime);

    List<OaLicenseBorrow> selectByStatusOrderByReturnTime(@Param("status") String status,
                                                          @Param("limit") int limit);

    long countByStatus(@Param("status") String status);

    long countCreatedBetween(@Param("start") LocalDateTime start,
                             @Param("end") LocalDateTime end);

    List<OaLicenseBorrow> selectByStatuses(@Param("statuses") Collection<String> statuses);

    List<OaLicenseBorrow> selectOverdueCandidates(@Param("status") String status,
                                                  @Param("now") LocalDateTime now);

    long countActiveByLicenseId(@Param("licenseId") Long licenseId,
                                @Param("statuses") Collection<String> statuses);

    int cancelForOffboard(@Param("tenantId") Long tenantId,
                          @Param("id") Long id,
                          @Param("cancellableStatuses") Collection<String> cancellableStatuses,
                          @Param("targetStatus") String targetStatus,
                          @Param("updateBy") String updateBy,
                          @Param("updateTime") LocalDateTime updateTime);

    long countBlockingByUserId(@Param("userId") Long userId,
                               @Param("statuses") Collection<String> statuses);
}
