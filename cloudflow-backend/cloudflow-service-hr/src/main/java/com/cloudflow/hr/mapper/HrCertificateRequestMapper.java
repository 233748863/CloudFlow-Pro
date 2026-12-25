package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrCertificateRequest;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface HrCertificateRequestMapper extends BaseMapper<HrCertificateRequest> {

    Page<HrCertificateRequest> selectMyPage(Page<HrCertificateRequest> page,
                                            @Param("tenantId") Long tenantId,
                                            @Param("employeeId") Long employeeId,
                                            @Param("status") String status,
                                            @Param("certificateType") String certificateType);

    List<HrCertificateRequest> selectRecentByEmployee(@Param("tenantId") Long tenantId,
                                                      @Param("employeeId") Long employeeId,
                                                      @Param("limit") int limit);

    int markIssued(@Param("tenantId") Long tenantId,
                   @Param("id") Long id,
                   @Param("pdfFileId") Long pdfFileId,
                   @Param("issuedAt") LocalDateTime issuedAt,
                   @Param("updateBy") String updateBy,
                   @Param("updateTime") LocalDateTime updateTime);

    int markCancelled(@Param("tenantId") Long tenantId,
                      @Param("id") Long id,
                      @Param("updateBy") String updateBy,
                      @Param("updateTime") LocalDateTime updateTime);

    int bindProcessInstanceIfEmpty(@Param("tenantId") Long tenantId,
                                   @Param("id") Long id,
                                   @Param("processInstanceId") String processInstanceId,
                                   @Param("updateTime") LocalDateTime updateTime);
}
