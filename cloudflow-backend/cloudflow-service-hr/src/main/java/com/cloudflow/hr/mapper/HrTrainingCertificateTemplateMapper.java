package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrTrainingCertificateTemplate;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrTrainingCertificateTemplateMapper extends BaseMapper<HrTrainingCertificateTemplate> {

    List<HrTrainingCertificateTemplate> selectTemplateList(@Param("tenantId") Long tenantId,
                                                           @Param("keyword") String keyword,
                                                           @Param("status") String status);
}
