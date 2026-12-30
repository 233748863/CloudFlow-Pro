package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaSupplierQualification;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OaSupplierQualificationMapper extends BaseMapper<OaSupplierQualification> {
    OaSupplierQualification selectForUpdate(@Param("id") Long id, @Param("tenantId") Long tenantId);

    List<OaSupplierQualification> selectBySupplierId(@Param("tenantId") Long tenantId, @Param("supplierId") Long supplierId);

    List<OaSupplierQualification> selectExpirableForScan(@Param("tenantId") Long tenantId);

    int clearVerifyFields(@Param("qualificationId") Long qualificationId);
}
