package com.cloudflow.hr.mapper;

import com.cloudflow.common.excel.importing.ImportReference;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface HrImportMapper {
    List<ImportReference> positions(@Param("tenantId") long tenantId);
    List<String> existingEmployees(@Param("tenantId") long tenantId, @Param("codes") List<String> codes);
}
