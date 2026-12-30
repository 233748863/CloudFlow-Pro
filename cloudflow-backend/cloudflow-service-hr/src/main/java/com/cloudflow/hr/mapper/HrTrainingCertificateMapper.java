package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrTrainingCertificate;
import com.cloudflow.hr.domain.vo.training.HrTrainingCertificateVO;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface HrTrainingCertificateMapper extends BaseMapper<HrTrainingCertificate> {

    IPage<HrTrainingCertificateVO> selectCertificatePage(Page<HrTrainingCertificateVO> page,
                                                         @Param("tenantId") Long tenantId,
                                                         @Param("employeeId") Long employeeId,
                                                         @Param("courseId") Long courseId,
                                                         @Param("sessionId") Long sessionId,
                                                         @Param("status") String status,
                                                         @Param("keyword") String keyword);

    HrTrainingCertificateVO selectCertificateById(@Param("tenantId") Long tenantId,
                                                  @Param("id") Long id);

    long countValidDuplicate(@Param("tenantId") Long tenantId,
                             @Param("employeeId") Long employeeId,
                             @Param("courseId") Long courseId,
                             @Param("sessionId") Long sessionId);

    List<HrTrainingCertificate> selectByEmployee(@Param("tenantId") Long tenantId,
                                                 @Param("employeeId") Long employeeId);

    List<HrTrainingCertificate> selectActiveByIds(@Param("tenantId") Long tenantId,
                                                  @Param("ids") Collection<Long> ids);

    int updatePdfFileId(@Param("tenantId") Long tenantId,
                        @Param("id") Long id,
                        @Param("pdfFileId") Long pdfFileId,
                        @Param("updateBy") String updateBy,
                        @Param("updateTime") LocalDateTime updateTime);

    int revokeCertificate(@Param("tenantId") Long tenantId,
                          @Param("id") Long id,
                          @Param("revokedReason") String revokedReason,
                          @Param("updateBy") String updateBy,
                          @Param("updateTime") LocalDateTime updateTime);
}
