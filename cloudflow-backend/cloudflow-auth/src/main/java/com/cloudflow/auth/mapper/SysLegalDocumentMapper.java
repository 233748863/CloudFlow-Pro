package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.auth.domain.SysLegalDocument;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SysLegalDocumentMapper extends BaseMapper<SysLegalDocument> {

    @InterceptorIgnore(tenantLine = "true")
    SysLegalDocument selectActiveByReleaseAndType(@Param("releaseId") Long releaseId,
                                                  @Param("docType") String docType,
                                                  @Param("status") String status);

    @InterceptorIgnore(tenantLine = "true")
    List<SysLegalDocument> selectActiveByRelease(@Param("releaseId") Long releaseId,
                                                 @Param("status") String status);
}
